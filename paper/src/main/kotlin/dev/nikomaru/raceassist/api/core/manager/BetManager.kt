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

package dev.nikomaru.raceassist.api.core.manager

import com.github.shynixn.mccoroutine.bukkit.launch
import dev.nikomaru.raceassist.RaceAssist
import dev.nikomaru.raceassist.api.VaultAPI
import dev.nikomaru.raceassist.api.core.manager.RaceManager.Companion.raceConfig
import dev.nikomaru.raceassist.data.database.BetList
import dev.nikomaru.raceassist.data.files.RaceUtils.getRaceConfig
import dev.nikomaru.raceassist.data.files.RaceUtils.save
import dev.nikomaru.raceassist.data.plugin.BetConfig
import dev.nikomaru.raceassist.data.value.IdentifiableRaceId
import dev.nikomaru.raceassist.event.LogDataType
import dev.nikomaru.raceassist.event.bet.BetEvent
import dev.nikomaru.raceassist.utils.lang.Lang
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.bukkit.Bukkit
import org.bukkit.OfflinePlayer
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.transactions.transaction
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.time.LocalDateTime
import java.util.*

class BetManager(val raceId: IdentifiableRaceId) : KoinComponent {
    val plugin: RaceAssist by inject()


    init {
        runBlocking {
            betConfig[raceId] = getRaceConfig(raceId).betConfig
        }
    }


    /**
     * 賭けが可能かを取得します。
     * @return ベットの可用性
     */
    fun getAvailable(): Boolean {

        return betConfig[raceId]!!.available
    }

    /**
     * 賭けの返却率を取得します。
     * @return ベットの返却率
     */

    fun getReturnPercent(): Int {

        return betConfig[raceId]!!.returnPercent
    }


    /**
     * 賭けのベット単位を取得します。
     * @return ベットのベット単位
     */

    fun getBetUnit(): Int {

        return betConfig[raceId]!!.betUnit
    }

    /**
     * 賭けの可用性を設定します。
     * @param available ベットの可用性
     */

    fun setAvailable(available: Boolean) {
        betConfig[raceId] = betConfig[raceId]!!.copy(available = available)
        save()
    }

    /**
     * 賭けの返却率を設定します。
     * @param returnPercent ベットの返却率
     */
    fun setReturnPercent(returnPercent: Int) {

        betConfig[raceId] = betConfig[raceId]!!.copy(returnPercent = returnPercent)
        save()
    }

    /**
     * 賭けのベット単位を設定します。
     * @param betUnit ベットのベット単位
     */

    fun setBetUnit(betUnit: Int) {
        betConfig[raceId] = betConfig[raceId]!!.copy(betUnit = betUnit)
        save()
    }

    /**
     * レースの預金残高を取得します。
     * @return レースの預金残高
     */

    fun getBalance(): Double {
        return betConfig[raceId]!!.money
    }

    /**
     * レースの預金残高をすべて引き出します。
     */

    fun withdrawAll() {
        val eco = VaultAPI.getEconomy()
        val amount = betConfig[raceId]!!.money
        val owner = raceConfig[raceId]!!.owner
        val beforePlayer = eco.getBalance(owner)
        runBlocking {
            eco.depositPlayer(owner, amount)
        }
        betConfig[raceId] = betConfig[raceId]!!.copy(money = 0.0)
        save()
        val afterPlayer = eco.getBalance(owner)
        plugin.logger.info("transactionId : ${UUID.randomUUID()}, owner : ${owner.name}, raceId: ${raceId}, beforePlayer : $beforePlayer, afterPlayer : $afterPlayer, beforeRecord : $amount, afterRecord : 0.0")
    }

    /**
     * プレイヤーからお金を引き、レースの預金残高に加算します。
     * @param player プレイヤー
     * @param amount 引き出す金額
     *
     */
    fun withdrawFromPlayer(player: OfflinePlayer, amount: Double, uniqueId: UUID) {
        val eco = VaultAPI.getEconomy()
        val beforePlayer = eco.getBalance(player)
        val beforeRecord = betConfig[raceId]!!.money
        runBlocking {
            VaultAPI.getEconomy().withdrawPlayer(player, amount)
            betConfig[raceId] = betConfig[raceId]!!.copy(money = betConfig[raceId]!!.money + amount)
            save()
        }
        val afterPlayer = eco.getBalance(player)
        val afterRecord = betConfig[raceId]!!.money
        plugin.logger.info("transactionId : $uniqueId, player : ${player.name}, raceId: ${raceId}, beforePlayer : $beforePlayer, afterPlayer : $afterPlayer, beforeRecord : $beforeRecord, afterRecord : $afterRecord")
    }

    /**
     * レースの預金残高からお金を引き、プレイヤーに加算します。
     * @param player プレイヤー
     * @param amount 引き出す金額
     */
    fun depositToPlayer(player: OfflinePlayer, amount: Double, uniqueId: UUID) {
        val eco = VaultAPI.getEconomy()
        val beforePlayer = eco.getBalance(player)
        val beforeRecord = betConfig[raceId]!!.money
        runBlocking {
            VaultAPI.getEconomy().depositPlayer(player, amount)
            betConfig[raceId] = betConfig[raceId]!!.copy(money = betConfig[raceId]!!.money - amount)
            save()
        }
        val afterPlayer = eco.getBalance(player)
        val afterRecord = betConfig[raceId]!!.money
        plugin.logger.info("transactionId : $uniqueId, player : ${player.name}, raceId: ${raceId}, beforePlayer : $beforePlayer, afterPlayer : $afterPlayer, beforeRecord : $beforeRecord, afterRecord : $afterRecord")
    }

    /**
     * Places one player's bets on this race after checking every rule a bet must pass.
     *
     * The betting GUI and the HTTP API both place bets through this function, so the rules live here only.
     * Nothing is placed unless all of them hold: betting is open, every unit count is 0 or more and at least one is
     * above 0, every jockey rides in this race, and the player can pay the total.
     *
     * Call it on the server thread: the balance check and the withdrawals must not interleave with another bet.
     *
     * @param player the player who pays
     * @param units bet units per jockey UUID; jockeys with 0 units are skipped
     * @return the placed bets, or the reason nothing was placed
     */
    fun placeBets(player: OfflinePlayer, units: Map<UUID, Int>): PlaceBetsResult {
        if (!getAvailable()) return PlaceBetsResult.Closed
        if (units.values.any { it < 0 }) return PlaceBetsResult.InvalidUnits

        val jockeys = RaceAssist.api.getRaceManager(raceId)?.getJockeys()?.associateBy { it.uniqueId }
            ?: return PlaceBetsResult.Closed
        units.keys.firstOrNull { it !in jockeys }?.let { return PlaceBetsResult.UnknownJockey(it) }

        val bets = units.filterValues { it > 0 }
        if (bets.isEmpty()) return PlaceBetsResult.NoBets

        // Sum as Long: a large unit count must not wrap around and slip past the balance check
        val total = bets.values.sumOf { it.toLong() } * getBetUnit()
        // BetList stores each amount as an Int
        if (total > Int.MAX_VALUE) return PlaceBetsResult.InvalidUnits
        if (VaultAPI.getEconomy().getBalance(player) < total) return PlaceBetsResult.NoMoney

        val placed = transaction {
            bets.mapNotNull { (jockeyId, count) ->
                val (error, betId, price) = pushBet(player, jockeys.getValue(jockeyId), count)
                // Checked above; it can only fail if the economy changed the balance in between
                if (error != null) null else PlacedBet(betId!!, jockeys.getValue(jockeyId), price)
            }
        }
        return PlaceBetsResult.Placed(placed)
    }

    /**
     * Places a single bet. It checks only the balance and that betting is open; [placeBets] checks every rule.
     * @return the error, the bet's row id and the amount paid
     */
    fun pushBet(player: OfflinePlayer, jockey: OfflinePlayer, multiple: Int): Triple<BetError?, UUID?, Int> {
        val uniqueId = UUID.randomUUID()
        val price = multiple * getBetUnit()
        val eco = VaultAPI.getEconomy()

        if (eco.getBalance(player) < price) {
            player.player?.sendMessage("no money")
            return Triple(BetError.NO_MONEY, null, 0)
        }
        if (!getAvailable()) {
            player.player?.sendMessage("not available")
            return Triple(BetError.NOT_AVAILABLE, null, 0)
        }


        transaction {
            BetList.insert { bet ->
                bet[raceId] = this@BetManager.raceId.raceId
                bet[playerUniqueId] = player.uniqueId.toString()
                bet[jockeyUniqueId] = jockey.uniqueId.toString()
                bet[betting] = price
                bet[timeStamp] = LocalDateTime.now()
                bet[rowUniqueId] = uniqueId.toString()
            }
        }

        val onlinePlayer = player.player
        onlinePlayer?.sendMessage(
            Lang.getComponent(
                "bet-complete-message-player",
                onlinePlayer.locale(),
                uniqueId.toString(),
                jockey.name.toString(),
                price
            )
        )

        withdrawFromPlayer(player, price.toDouble(), uniqueId)
        Bukkit.getScheduler().runTaskAsynchronously(plugin, Runnable {
            BetEvent(LogDataType.BET, raceId, player, jockey, price).callEvent()
        })
        return Triple(null, uniqueId, price)
    }

    /**
     * 賭けの設定を保存します。
     */

    private fun save() {
        plugin.launch {
            withContext(Dispatchers.IO) {
                getRaceConfig(raceId).copy(betConfig = betConfig[raceId]!!).save()
            }
        }
    }

    companion object {
        val betConfig = hashMapOf<IdentifiableRaceId, BetConfig>()
    }

}