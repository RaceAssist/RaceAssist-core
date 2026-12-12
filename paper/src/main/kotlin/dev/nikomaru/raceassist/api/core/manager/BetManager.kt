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
import java.util.concurrent.ConcurrentHashMap

class BetManager(val raceId: IdentifiableRaceId) : KoinComponent {
    val plugin: RaceAssist by inject()

    // Commands pass an OperateRaceId and the GUI and HTTP API a RaceId, so the cache is keyed by the plain id
    private val key = raceId.raceId

    init {
        // Read the race file only the first time. After that the cached config is the newest one: saves run
        // asynchronously, so reading the file again could roll back pool money or settings that are not saved yet.
        if (!betConfig.containsKey(key)) {
            val loaded = runBlocking { getRaceConfig(raceId).betConfig }
            betConfig.putIfAbsent(key, loaded)
        }
    }

    private val config: BetConfig
        get() = betConfig[key]!!


    /**
     * 賭けが可能かを取得します。
     * @return ベットの可用性
     */
    fun getAvailable(): Boolean {

        return config.available
    }

    /**
     * 賭けの返却率を取得します。
     * @return ベットの返却率
     */

    fun getReturnPercent(): Int {

        return config.returnPercent
    }


    /**
     * 賭けのベット単位を取得します。
     * @return ベットのベット単位
     */

    fun getBetUnit(): Int {

        return config.betUnit
    }

    /**
     * 賭けの可用性を設定します。
     * @param available ベットの可用性
     */

    fun setAvailable(available: Boolean) {
        update { it.copy(available = available) }
    }

    /**
     * 賭けの返却率を設定します。
     * @param returnPercent ベットの返却率
     */
    fun setReturnPercent(returnPercent: Int) {

        update { it.copy(returnPercent = returnPercent) }
    }

    /**
     * 賭けのベット単位を設定します。
     * @param betUnit ベットのベット単位
     */

    fun setBetUnit(betUnit: Int) {
        update { it.copy(betUnit = betUnit) }
    }

    /**
     * レースの預金残高を取得します。
     * @return レースの預金残高
     */

    fun getBalance(): Double {
        return config.money
    }

    /**
     * レースの預金残高をすべて引き出します。
     */

    fun withdrawAll() {
        val eco = VaultAPI.getEconomy()
        val amount = config.money
        val owner = raceConfig[raceId]!!.owner
        val beforePlayer = eco.getBalance(owner)
        runBlocking {
            eco.depositPlayer(owner, amount)
        }
        update { it.copy(money = 0.0) }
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
        val beforeRecord = config.money
        runBlocking {
            VaultAPI.getEconomy().withdrawPlayer(player, amount)
            update { it.copy(money = it.money + amount) }
        }
        val afterPlayer = eco.getBalance(player)
        val afterRecord = config.money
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
        val beforeRecord = config.money
        runBlocking {
            VaultAPI.getEconomy().depositPlayer(player, amount)
            update { it.copy(money = it.money - amount) }
        }
        val afterPlayer = eco.getBalance(player)
        val afterRecord = config.money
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

        // Read from the race file rather than through a RaceManager, whose constructor reloads the shared race cache
        // and could drop a staff edit whose save is still pending
        val jockeys = runBlocking { getRaceConfig(raceId) }.jockeys.associateBy { it.uniqueId }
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
     * Changes the cached bet config in one atomic step and saves it.
     */
    private fun update(change: (BetConfig) -> BetConfig) {
        betConfig.computeIfPresent(key) { _, config -> change(config) }
        save()
    }

    /**
     * 賭けの設定を保存します。
     */

    private fun save() {
        plugin.launch {
            withContext(Dispatchers.IO) {
                // The cache is read at write time, so the newest config is written; nothing is written when the
                // race was deleted in the meantime
                getRaceConfig(raceId).copy(betConfig = betConfig[key] ?: return@withContext).save()
            }
        }
    }

    companion object {
        // Plain race id -> bet config, shared by every BetManager of that race. Used from the server thread and from
        // the asynchronous saves, so it is a concurrent map.
        private val betConfig = ConcurrentHashMap<String, BetConfig>()

        /**
         * Drops the cached bet config of a race whose file was created or deleted, so the next BetManager reads it.
         * @param raceId the race
         */
        internal fun forget(raceId: IdentifiableRaceId) {
            betConfig.remove(raceId.raceId)
        }
    }

}