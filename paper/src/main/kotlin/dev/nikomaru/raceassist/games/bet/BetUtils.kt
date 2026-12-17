/*
 * Copyright © 2021-2024 Nikomaru <nikomaru@nikomaru.dev>
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package dev.nikomaru.raceassist.games.bet

import java.text.NumberFormat
import net.kyori.adventure.text.Component
import dev.nikomaru.raceassist.RaceAssist
import dev.nikomaru.raceassist.api.core.manager.BetManager
import dev.nikomaru.raceassist.api.core.manager.betListMutex
import dev.nikomaru.raceassist.data.database.BetList
import dev.nikomaru.raceassist.data.database.BetListData
import dev.nikomaru.raceassist.data.value.IdentifiableRaceId
import dev.nikomaru.raceassist.utils.Utils.locale
import dev.nikomaru.raceassist.utils.Utils.toOfflinePlayer
import dev.nikomaru.raceassist.utils.Utils.toUUID
import dev.nikomaru.raceassist.utils.coroutines.minecraft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.bukkit.Bukkit
import org.bukkit.OfflinePlayer
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.experimental.newSuspendedTransaction
import java.math.RoundingMode
import java.util.*
import java.util.logging.Level
import dev.nikomaru.raceassist.utils.translation.Translations.sendTranslated
import net.kyori.adventure.text.minimessage.translation.Argument

object BetUtils {

    suspend fun deleteBetData(raceId: IdentifiableRaceId) {
        newSuspendedTransaction(Dispatchers.IO) {
            BetList.deleteWhere { BetList.raceId eq raceId.raceId }
        }
    }

    /**
     * Deletes the bets that match [where] and returns them. Call it only while holding [betListMutex] (it does not
     * take the lock, which is not reentrant), so no bet is ever paid out or refunded twice. Each claimed row is logged
     * before any money moves, so a settlement lost to a crash or shutdown can be redone by hand.
     */
    private suspend fun BetManager.claimBets(where: Op<Boolean>): List<BetListData> = newSuspendedTransaction(Dispatchers.IO) {
        BetList.selectAll().where(where).map { it.toBetListData() }.also { BetList.deleteWhere { where } }
    }.onEach {
        plugin.logger.info("Claimed bet ${it.rowUniqueId}: race ${it.raceId}, player ${it.playerUniqueId}, jockey ${it.jockeyUniqueId}, stake ${it.betting}")
    }

    /** Writes claimed bets back, so a bet whose refund the economy refused can be refunded again later. */
    private suspend fun restoreBets(bets: List<BetListData>) = newSuspendedTransaction(Dispatchers.IO) {
        bets.forEach { bet ->
            BetList.insert {
                it[rowUniqueId] = bet.rowUniqueId.toString()
                it[raceId] = bet.raceId
                it[timeStamp] = bet.timeStamp
                it[playerUniqueId] = bet.playerUniqueId.toString()
                it[jockeyUniqueId] = bet.jockeyUniqueId.toString()
                it[betting] = bet.betting
            }
        }
    }

    /** The total amount of the bets that match [where]. */
    suspend fun sumBets(where: Op<Boolean>): Int = newSuspendedTransaction(Dispatchers.IO) {
        BetList.selectAll().where(where).sumOf { it[BetList.betting] }
    }

    /**
     * Refunds the bets of [raceId] that match [where] from the race's pool: claims them, then pays each player back on
     * the server thread. A bet whose refund the economy refuses is written back, so it can be refunded again later.
     * @param where must only match rows of [raceId]
     * @param executor gets one line per refund, and one per refused refund
     * @return true if every claimed bet was refunded
     */
    suspend fun refundBets(raceId: IdentifiableRaceId, executor: CommandSender, where: Op<Boolean>): Boolean {
        val betManager = RaceAssist.api.getBetManager(raceId) ?: return false
        val owner = RaceAssist.api.getRaceManager(raceId)?.getOwner() ?: return false
        // Held until the money has moved, so an overlapping payout cannot pay the same pool to the owner meanwhile.
        // Once the rows are claimed, the payments must run even if the caller is cancelled.
        return betListMutex.withLock {
            withContext(NonCancellable) {
                val bets = betManager.claimBets(where)
                val refused = withContext(Dispatchers.minecraft) {
                    betManager.settle(bets) { bet ->
                        val receiver = Bukkit.getOfflinePlayer(bet.playerUniqueId)
                        val paid = betManager.depositToPlayer(receiver, bet.betting.toDouble(), bet.rowUniqueId)
                        runCatching {
                            if (paid) {
                                executor.sendTranslated(
                                    "raceassist.bet.refund.sent",
                                    Argument.string("player", receiver.name.toString()),
                                    Argument.numeric("amount", bet.betting),
                                )
                                receiver.player?.sendTranslated(
                                    "raceassist.bet.refund.received",
                                    Argument.string("owner", owner.name.toString()),
                                    Argument.string("race_id", bet.raceId),
                                    Argument.string("jockey", bet.jockeyUniqueId.toOfflinePlayer().name.toString()),
                                    Argument.numeric("amount", bet.betting),
                                )
                            } else {
                                executor.sendTranslated(
                                    "raceassist.bet.refund.failed",
                                    Argument.string("player", receiver.name.toString()),
                                    Argument.numeric("amount", bet.betting),
                                )
                            }
                        }
                        paid
                    }
                }
                if (refused.isNotEmpty()) restoreBets(refused)
                refused.isEmpty()
            }
        }
    }

    /**
     * Runs [pay] for each claimed bet and returns the ones that were not paid: [pay] returned false, or threw. [pay]
     * returns the result of [BetManager.depositToPlayer], which throws only before any money moves, so a bet returned
     * here was never paid.
     */
    private fun BetManager.settle(bets: List<BetListData>, pay: (BetListData) -> Boolean): List<BetListData> = bets.filter { bet ->
        runCatching { !pay(bet) }.getOrElse {
            plugin.logger.log(Level.SEVERE, "Bet ${bet.rowUniqueId} (player ${bet.playerUniqueId}, stake ${bet.betting}) was claimed but not paid", it)
            true
        }
    }

    suspend fun listBetData(raceId: IdentifiableRaceId): ArrayList<BetListData> {
        val list = arrayListOf<BetListData>()
        newSuspendedTransaction(Dispatchers.IO) {
            BetList.selectAll().where { BetList.raceId eq raceId.raceId }.forEach {
                list.add(it.toBetListData())
            }
        }
        return list
    }

    /**
     * Lists the bets a player has placed that are not paid out yet, on every race.
     * @param player the player's UUID
     */
    suspend fun listPlayerBetData(player: UUID): List<BetListData> = newSuspendedTransaction(Dispatchers.IO) {
        BetList.selectAll().where { BetList.playerUniqueId eq player.toString() }.map { it.toBetListData() }
    }

    private fun ResultRow.toBetListData() = BetListData(
        this[BetList.rowUniqueId].toUUID(),
        this[BetList.timeStamp],
        this[BetList.playerUniqueId].toUUID(),
        this[BetList.jockeyUniqueId].toUUID(),
        this[BetList.betting],
        this[BetList.raceId],
    )

    suspend fun getBetSum(raceId: IdentifiableRaceId) = sumBets(BetList.raceId eq raceId.raceId)

    suspend fun getJockeyBetSum(raceId: IdentifiableRaceId, jockey: OfflinePlayer) =
        sumBets((BetList.jockeyUniqueId eq jockey.uniqueId.toString()) and (BetList.raceId eq raceId.raceId))

    fun playerCanPay(raceId: IdentifiableRaceId, amount: Int, executor: CommandSender): Boolean {
        val raceManager = RaceAssist.api.getRaceManager(raceId) ?: return false
        val betManager = RaceAssist.api.getBetManager(raceId) ?: return false
        val owner = raceManager.getOwner()
        val can = betManager.getBalance() >= amount
        if (!can) {
            executor.sendTranslated("raceassist.bet.not_enough_money")
            if (owner is Player) {
                owner.sendTranslated("raceassist.bet.pool_insufficient")
            }
        }
        return can
    }

    /**
     * Pays out a race won by [jockey]: claims every bet of the race, pays the winning ones on the server thread, then
     * pays what is left in the pool to the owner. With no bets to claim, the whole pool goes to the owner. Winnings the
     * economy refuses stay in the pool instead of going to the owner, and are reported to [sender]; so does an owner's
     * share the economy refuses.
     * @return true if every winner and the owner were paid
     */
    suspend fun payDividend(jockey: OfflinePlayer, raceId: IdentifiableRaceId, sender: CommandSender, locale: Locale): Boolean {
        val betManager = RaceAssist.api.getBetManager(raceId) ?: run {
            sender.sendTranslated("raceassist.error.race_not_found", Argument.string("race_id", raceId.toString()))
            return false
        }
        val owner = RaceAssist.api.getRaceManager(raceId)!!.getOwner()
        // Held until the owner is paid, so a bet placed or refunded meanwhile is not swept into the owner's share.
        // Once the rows are claimed, the payments must run even if the caller is cancelled.
        return betListMutex.withLock {
            withContext(NonCancellable) {
                val bets = betManager.claimBets(BetList.raceId eq raceId.raceId)
                if (bets.isEmpty()) sender.sendTranslated("raceassist.bet.no_bets")
                val winners = bets.filter { it.jockeyUniqueId == jockey.uniqueId }
                // The rows are deleted, so the odds come from the claimed list
                val odds = calculateOdds(bets.sumOf { it.betting }, winners.sumOf { it.betting }, betManager.getReturnPercent())
                sender.sendTranslated("raceassist.bet.payout.started", Argument.string("amount", NumberFormat.getInstance().format(betManager.getBalance())))
                withContext(Dispatchers.minecraft) {
                    val unpaid = betManager.settle(winners) { bet ->
                        val returnAmount = payout(bet.betting, odds)
                        val returnPlayer = Bukkit.getOfflinePlayer(bet.playerUniqueId)
                        val paid = betManager.depositToPlayer(returnPlayer, returnAmount, bet.rowUniqueId)
                        runCatching {
                            if (paid) {
                                sender.sendTranslated(
                                    "raceassist.bet.payout.sent",
                                    Argument.string("player", returnPlayer.name.toString()),
                                    Argument.string("amount", NumberFormat.getInstance().format(returnAmount)),
                                )
                                returnPlayer.player?.sendTranslated(
                                    "raceassist.bet.payout.received",
                                    Argument.string("race_id", raceId.toString()),
                                    Argument.string("player", returnPlayer.name.toString()),
                                    Argument.string("jockey", jockey.name.toString()),
                                    Argument.string("amount", NumberFormat.getInstance().format(returnAmount)),
                                )
                            } else {
                                sender.sendTranslated(
                                    "raceassist.bet.payout.failed",
                                    Argument.string("player", returnPlayer.name.toString()),
                                    Argument.string("amount", NumberFormat.getInstance().format(returnAmount)),
                                )
                            }
                        }
                        paid
                    }
                    val share = betManager.getBalance() - unpaid.sumOf { payout(it.betting, odds) }
                    val ownerPaid = when {
                        unpaid.isEmpty() -> { betManager.withdrawAll(); betManager.getBalance() <= 0.0 }
                        // Refused winnings stay in the pool; only the rest is the owner's
                        share > 0 -> betManager.depositToPlayer(owner, share, UUID.randomUUID())
                        else -> true
                    }
                    if (unpaid.isEmpty() && ownerPaid) {
                        sender.sendTranslated(
                            "raceassist.bet.payout.completed",
                            Argument.string("amount", NumberFormat.getInstance().format(share)),
                            Argument.string("owner", owner.name.toString()),
                        )
                        true
                    } else {
                        sender.sendTranslated("raceassist.bet.payout.unpaid", Argument.string("amount", NumberFormat.getInstance().format(betManager.getBalance())))
                        false
                    }
                }
            }
        }
    }

    suspend fun getOdds(raceId: IdentifiableRaceId, jockey: OfflinePlayer): Double = calculateOdds(
        getBetSum(raceId),
        getJockeyBetSum(raceId, jockey),
        RaceAssist.api.getBetManager(raceId)!!.getReturnPercent(),
    )

    /**
     * The odds of a jockey: the race's pool after the return rate, divided by the amount bet on the jockey, rounded
     * down to 2 decimal places.
     * @param pool the amount bet on the race
     * @param jockeyPool the amount bet on the jockey
     * @param returnPercent the share of the pool paid back, in percent
     */
    fun calculateOdds(pool: Int, jockeyPool: Int, returnPercent: Int): Double {
        val jockeySum = if (jockeyPool == 0) 0.0001 else jockeyPool.toDouble()
        val rate = returnPercent.toDouble() / 100
        return ((pool * rate) / jockeySum).toBigDecimal().setScale(2, RoundingMode.DOWN).toDouble()
    }

    /**
     * What a bet of [betting] pays at [odds], multiplied as exact decimals: in Double, 25 × 1.12 is 28.000000000000004
     * and would pay more than a pool of 28.
     */
    fun payout(betting: Int, odds: Double): Double = (betting.toBigDecimal() * odds.toBigDecimal()).toDouble()

}