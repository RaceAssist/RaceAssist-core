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

import net.kyori.adventure.text.Component
import com.github.shynixn.mccoroutine.bukkit.launch
import dev.nikomaru.raceassist.RaceAssist
import dev.nikomaru.raceassist.api.VaultAPI
import dev.nikomaru.raceassist.data.database.BetList
import dev.nikomaru.raceassist.data.files.RaceUtils.getRaceConfig
import dev.nikomaru.raceassist.data.files.RaceUtils.updateRaceConfig
import dev.nikomaru.raceassist.data.plugin.BetConfig
import dev.nikomaru.raceassist.data.value.IdentifiableRaceId
import dev.nikomaru.raceassist.event.LogDataType
import dev.nikomaru.raceassist.event.bet.BetEvent
import dev.nikomaru.raceassist.utils.coroutines.minecraft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import net.milkbowl.vault.economy.Economy
import net.milkbowl.vault.economy.EconomyResponse
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.bukkit.Bukkit
import org.bukkit.OfflinePlayer
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.transactions.experimental.newSuspendedTransaction
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.time.LocalDateTime
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import dev.nikomaru.raceassist.utils.translation.Translations.sendTranslated
import net.kyori.adventure.text.minimessage.translation.Argument

/**
 * Lets one caller at a time place bets, settle a payout or refund (from claiming the rows until the money has moved), or
 * delete a race, so no bet is paid twice and no pool is paid out while another settlement is using it. Not reentrant.
 */
internal val betListMutex = Mutex()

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
        get() = betConfig[key] ?: error("Race $key was deleted")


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
     * レースの預金残高をすべてオーナーに支払います。サーバースレッドで呼び出してください。
     */

    fun withdrawAll() {
        val amount = config.money
        if (amount <= 0.0) {
            // Double payouts can leave the pool a rounding error below zero, which the economy would refuse to deposit
            update { it.copy(money = 0.0) }
            return
        }
        depositToPlayer(RaceAssist.api.getRaceManager(raceId)!!.getOwner(), amount, UUID.randomUUID())
    }

    /**
     * プレイヤーからお金を引き、レースの預金残高に加算します。サーバースレッドで呼び出してください。
     * @param player プレイヤー
     * @param amount 引き出す金額
     * @return 引き出せた場合 true。失敗した場合、預金残高は変わりません
     */
    fun withdrawFromPlayer(player: OfflinePlayer, amount: Double, uniqueId: UUID): Boolean =
        transfer(player, amount, uniqueId) { it.withdrawPlayer(player, amount) }

    /**
     * レースの預金残高からお金を引き、プレイヤーに加算します。サーバースレッドで呼び出してください。
     * @param player プレイヤー
     * @param amount 支払う金額
     * @return 支払えた場合 true。失敗した場合、預金残高は変わりません
     */
    fun depositToPlayer(player: OfflinePlayer, amount: Double, uniqueId: UUID): Boolean =
        transfer(player, -amount, uniqueId) { it.depositPlayer(player, amount) }

    /**
     * Moves money between [player] and the pool, changing the pool by [poolChange] only when the economy accepts.
     * A failure is logged as severe with the player's UUID and the amount, so staff can settle it by hand.
     */
    private fun transfer(player: OfflinePlayer, poolChange: Double, uniqueId: UUID, move: (Economy) -> EconomyResponse): Boolean {
        val eco = VaultAPI.getEconomy()
        // The balances are only logged; reading them must not throw around the move, so a throw always means no money moved
        val beforePlayer = runCatching { eco.getBalance(player) }.getOrNull()
        val beforeRecord = config.money
        // Success is the response's type alone: a provider may refuse with a null message
        val error = runCatching { move(eco) }.fold({ if (it.transactionSuccess()) null else it.errorMessage ?: "${it.type}" }, { it.toString() })
        if (error != null) {
            plugin.logger.severe("transactionId : $uniqueId FAILED, player : ${player.name} (${player.uniqueId}), raceId: ${raceId}, poolChange : $poolChange, error : $error")
            return false
        }
        update { it.copy(money = it.money + poolChange) }
        plugin.logger.info("transactionId : $uniqueId, player : ${player.name}, raceId: ${raceId}, beforePlayer : $beforePlayer, afterPlayer : ${runCatching { eco.getBalance(player) }.getOrNull()}, beforeRecord : $beforeRecord, afterRecord : ${config.money}")
        return true
    }

    /**
     * Places one player's bets on this race after checking every rule a bet must pass.
     *
     * The betting GUI and the HTTP API both place bets through this function, so the rules live here only.
     * Nothing is placed unless all of them hold: betting is open, every unit count is 0 or more and at least one is
     * above 0, every jockey rides in this race, and the player can pay the total.
     *
     * Callable from any thread. Placements on every race run one at a time, and the open check and the withdrawal run
     * together on the server thread, so betting cannot close in between. The rows are written in one transaction; if
     * that fails, the money is given back and the exception is rethrown.
     *
     * Never call it through runBlocking on the server thread: another placement or payout may hold the lock it waits for
     * while that one waits for the server thread, which freezes the server.
     *
     * @param player the player who pays
     * @param units bet units per jockey UUID; jockeys with 0 units are skipped
     * @return the placed bets, or the reason nothing was placed
     */
    suspend fun placeBets(player: OfflinePlayer, units: Map<UUID, Int>): PlaceBetsResult = betListMutex.withLock {
        // Checked again with the withdrawal; checked here first so a closed race reports that before any bet error
        if (!getAvailable()) return PlaceBetsResult.Closed
        if (units.values.any { it < 0 }) return PlaceBetsResult.InvalidUnits

        // The cached jockeys, as RaceManager.getJockeys() returns them; on IO because a race's first RaceManager reads its file
        val raceManager = withContext(Dispatchers.IO) { RaceAssist.api.getRaceManager(raceId) } ?: error("Race $key was deleted")
        val jockeys = raceManager.getJockeys().associateBy { it.uniqueId }
        units.keys.firstOrNull { it !in jockeys }?.let { return PlaceBetsResult.UnknownJockey(it) }

        val bets = units.filterValues { it > 0 }
        if (bets.isEmpty()) return PlaceBetsResult.NoBets

        val betUnit = getBetUnit()
        // Sum as Long: a large unit count must not wrap around and slip past the balance check
        val total = bets.values.sumOf { it.toLong() } * betUnit
        // BetList stores each amount as an Int
        if (total > Int.MAX_VALUE) return PlaceBetsResult.InvalidUnits

        val placed = bets.map { (jockeyId, count) -> PlacedBet(UUID.randomUUID(), jockeys.getValue(jockeyId), count * betUnit) }
        val transactionId = UUID.randomUUID()
        // Once the money is taken, a cancelled caller must still write the rows or give the money back
        withContext(NonCancellable) {
            val refused = withContext(Dispatchers.minecraft) {
                when {
                    !getAvailable() -> PlaceBetsResult.Closed
                    VaultAPI.getEconomy().getBalance(player) < total -> PlaceBetsResult.NoMoney
                    !withdrawFromPlayer(player, total.toDouble(), transactionId) -> PlaceBetsResult.NoMoney
                    else -> null
                }
            }
            if (refused != null) return@withContext refused
            try {
                newSuspendedTransaction(Dispatchers.IO) {
                    placed.forEach { placedBet ->
                        BetList.insert { bet ->
                            bet[raceId] = this@BetManager.raceId.raceId
                            bet[playerUniqueId] = player.uniqueId.toString()
                            bet[jockeyUniqueId] = placedBet.jockey.uniqueId.toString()
                            bet[betting] = placedBet.amount
                            bet[timeStamp] = LocalDateTime.now()
                            bet[rowUniqueId] = placedBet.id.toString()
                        }
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.minecraft) { depositToPlayer(player, total.toDouble(), transactionId) }
                throw e
            }
            placed.forEach { placedBet ->
                player.player?.sendTranslated(
                    "raceassist.bet.placed",
                    Argument.string("bet_id", placedBet.id.toString()),
                    Argument.string("jockey", placedBet.jockey.name.toString()),
                    Argument.numeric("amount", placedBet.amount),
                )
                // BetEvent is asynchronous, and Paper refuses to fire one on the server thread
                Bukkit.getScheduler().runTaskAsynchronously(plugin, Runnable {
                    BetEvent(LogDataType.BET, raceId, player, placedBet.jockey, placedBet.amount).callEvent()
                })
            }
            PlaceBetsResult.Placed(placed)
        }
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
            // The cache is read at write time, so the newest config is written; nothing is written when the race was
            // deleted in the meantime. Only the bet config is replaced: RaceManager owns the rest of the file.
            updateRaceConfig(raceId) { file -> betConfig[key]?.let { file.copy(betConfig = it) } }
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