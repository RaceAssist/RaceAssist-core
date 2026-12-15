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
import dev.nikomaru.raceassist.games.bet.data.TempBetData
import dev.nikomaru.raceassist.games.bet.gui.BetGui.Companion.AllPlayers
import dev.nikomaru.raceassist.data.database.BetList
import dev.nikomaru.raceassist.data.database.BetListData
import dev.nikomaru.raceassist.data.value.IdentifiableRaceId
import dev.nikomaru.raceassist.utils.Utils.locale
import dev.nikomaru.raceassist.utils.Utils.toUUID
import dev.nikomaru.raceassist.utils.coroutines.minecraft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.bukkit.Bukkit
import org.bukkit.OfflinePlayer
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.experimental.newSuspendedTransaction
import java.math.RoundingMode
import java.util.*

object BetUtils {

    val tempBetDataList = ArrayList<TempBetData>()

    suspend fun deleteBetData(raceId: IdentifiableRaceId): ArrayList<BetListData> {
        val list = arrayListOf<BetListData>()
        newSuspendedTransaction {
            BetList.selectAll().where { BetList.raceId eq raceId.raceId }.forEach {
                list.add(it.toBetListData())
            }
        }
        newSuspendedTransaction(Dispatchers.IO) {
            BetList.deleteWhere { BetList.raceId eq raceId.raceId }

        }
        return list
    }

    fun removePlayerTempBetData(player: Player) {
        val removeList = arrayListOf<TempBetData>()
        tempBetDataList.stream().filter { it.player == player }.forEach { removeList.add(it) }
        removeList.forEach { tempBetDataList.remove(it) }
    }

    fun initializePlayerTempBetData(raceId: IdentifiableRaceId, sender: Player) {
        AllPlayers[raceId]?.forEach { jockey ->
            tempBetDataList.add(TempBetData(raceId, sender, jockey, 0))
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

    suspend fun getBetSum(raceId: IdentifiableRaceId) = newSuspendedTransaction(Dispatchers.IO) {
        BetList.selectAll().where { BetList.raceId eq raceId.raceId }.sumOf {
            it[BetList.betting]
        }
    }

    suspend fun getJockeyBetSum(raceId: IdentifiableRaceId, jockey: OfflinePlayer) = newSuspendedTransaction(Dispatchers.IO) {
        BetList.selectAll()
            .where { (BetList.jockeyUniqueId eq jockey.uniqueId.toString()) and (BetList.raceId eq raceId.raceId) }
            .sumOf { it[BetList.betting] }
    }

    suspend fun getRowBet(raceId: IdentifiableRaceId, row: UUID) = newSuspendedTransaction(Dispatchers.IO) {
        BetList.selectAll().where { (BetList.rowUniqueId eq row.toString()) and (BetList.raceId eq raceId.raceId) }
            .sumOf { it[BetList.betting] }
    }

    fun playerCanPay(raceId: IdentifiableRaceId, amount: Int, executor: CommandSender): Boolean {
        val raceManager = RaceAssist.api.getRaceManager(raceId) ?: return false
        val betManager = RaceAssist.api.getBetManager(raceId) ?: return false
        val owner = raceManager.getOwner()
        val can = betManager.getBalance() >= amount
        if (!can) {
            executor.sendMessage(Component.translatable("raceassist.no-have-money"))
            if (owner is Player) {
                owner.sendMessage(Component.translatable("raceassist.no-have-money-owner"))
            }
        }
        return can
    }

    //払い戻し
    suspend fun payDividend(jockey: OfflinePlayer, raceId: IdentifiableRaceId, sender: CommandSender, locale: Locale) {
        val odds = getOdds(raceId, jockey)
        val betManager = RaceAssist.api.getBetManager(raceId) ?: return sender.sendMessage("レースが存在しません")
        val beforeAmount = betManager.getBalance()
        sender.sendRichMessage("<green>払い戻し開始 <yellow>銀行残高: $beforeAmount")
        newSuspendedTransaction(Dispatchers.IO) {
            BetList.selectAll()
                .where { (BetList.jockeyUniqueId eq jockey.uniqueId.toString()) and (BetList.raceId eq raceId.raceId) }
                .forEach {
                    val returnAmount = it[BetList.betting] * odds
                    val returnPlayer = Bukkit.getOfflinePlayer(it[BetList.playerUniqueId].toUUID())
                    withContext(Dispatchers.minecraft) {
                        betManager.depositToPlayer(returnPlayer, returnAmount, UUID.randomUUID())
                    }
                    sender.sendMessage(Component.translatable("raceassist.paid-bet-creator", Component.text(returnPlayer.name.toString()), Component.text(NumberFormat.getInstance().format(returnAmount))))
                    returnPlayer.player?.sendMessage(
                        Component.translatable("raceassist.paid-bet-player", Component.text(raceId.toString()), Component.text(returnPlayer.name.toString()), Component.text(jockey.name.toString()), Component.text(NumberFormat.getInstance().format(returnAmount)))
                    )
                }
            BetList.deleteWhere { BetList.raceId eq raceId.raceId }
            val afterAmount = betManager.getBalance()
            val owner = RaceAssist.api.getRaceManager(raceId)!!.getOwner()
            sender.sendRichMessage("<green>払い戻し完了 <yellow>利益: $afterAmount が owner: ${owner.name} に振り込まれました")
            betManager.withdrawAll()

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

}