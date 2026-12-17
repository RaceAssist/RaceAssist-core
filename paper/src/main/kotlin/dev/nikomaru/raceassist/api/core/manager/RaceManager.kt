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
import dev.nikomaru.raceassist.data.files.RaceUtils
import dev.nikomaru.raceassist.data.plugin.RaceConfig
import dev.nikomaru.raceassist.data.value.IdentifiablePlaceId
import dev.nikomaru.raceassist.data.value.IdentifiableRaceId
import kotlinx.coroutines.runBlocking
import org.bukkit.OfflinePlayer
import org.bukkit.command.CommandSender
import org.bukkit.command.ConsoleCommandSender
import org.bukkit.entity.Player
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import dev.nikomaru.raceassist.utils.translation.Translations.sendTranslated

class RaceManager(val raceId: IdentifiableRaceId) : KoinComponent {
    val plugin: RaceAssist by inject()

    // Commands pass an OperateRaceId and the GUI and HTTP API a RaceId, so the cache is keyed by the plain id
    private val key = raceId.raceId

    init {
        // Read the race file only the first time: while a save is pending the cache is newer than the file
        if (!raceConfig.containsKey(key)) {
            val loaded = runBlocking { RaceUtils.getRaceConfig(raceId) }
            raceConfig.putIfAbsent(key, loaded)
        }
    }

    // Getters hand out copies: the cached config is shared and must change only through update
    private val config: RaceConfig
        get() = raceConfig[key] ?: error("Race $key was deleted")

    /**
     * 今のレースコンフィグをベースとして新しいレースコンフィグを作成します。
     * @param newRaceId 新しいレースID
     * @param owner 新しいレースのオーナー
     */
    fun copyRace(newRaceId: IdentifiableRaceId, owner: OfflinePlayer) {
        plugin.launch {
            // The cached bet settings are stale (BetManager owns them), and the pool money stays with this race
            val betConfig = RaceUtils.getRaceConfig(raceId).betConfig.copy(available = false, money = 0.0)
            val copy = config.copy(
                raceId = newRaceId,
                owner = owner,
                staff = arrayListOf(owner),
                betConfig = betConfig,
                jockeys = arrayListOf()
            )
            if (RaceUtils.createRaceConfig(copy)) {
                forget(newRaceId)
                BetManager.forget(newRaceId)
            }
        }
    }

    /**
     * CommandSenderがレースを管理できるかを確認します。
     * @param sender CommandSender
     */

    fun senderHasControlPermission(sender: CommandSender): Boolean {
        if (sender is ConsoleCommandSender) {
            return true
        }
        (sender as Player)
        if (!existStaff(sender)) {
            sender.sendTranslated("raceassist.error.no_permission")
            return false
        }
        return true
    }

    /**
     * レースの競技場Idを取得します。
     * @return 競技場Id
     */

    fun getPlaceId(): IdentifiablePlaceId {
        return config.placeId
    }


    /**
     * レースのオーナーを取得します。
     * @return オーナー
     */
    fun getOwner(): OfflinePlayer {
        return config.owner
    }

    /**
     * レースのスタッフを取得します。
     * @return スタッフのリスト
     */
    fun getJockeys(): ArrayList<OfflinePlayer> {
        return ArrayList(config.jockeys)
    }

    /**
     * レースのスタッフを取得します。
     * @return スタッフのリスト
     */

    fun getStaffs(): ArrayList<OfflinePlayer> {
        return ArrayList(config.staff)
    }

    /**
     * レースのスタッフを追加します。
     * @param player 追加するプレイヤー
     * @return 追加できたかどうか(存在したらfalse)
     */

    fun addStaff(player: OfflinePlayer): Boolean {
        if (player in config.staff) {
            return false
        }
        update { it.copy(staff = ArrayList(it.staff + player)) }
        return true
    }

    /**
     * レースのスタッフを削除します。
     * @param player 削除するプレイヤー
     * @return 削除できたかどうか(存在しなかったらfalse)
     */

    fun removeStaff(player: OfflinePlayer): Boolean {
        if (player !in config.staff) {
            return false
        }
        update { it.copy(staff = ArrayList(it.staff - player)) }
        return true
    }


    /**
     * レースのスタッフにプレイヤーが含まれているか確認します。
     * @param player プレイヤー
     */

    fun existStaff(player: OfflinePlayer): Boolean {
        return isStaff(config, player)
    }

    /**
     * レースの騎手を追加します。
     * @param jockey 追加する騎手
     */
    fun addJockey(jockey: OfflinePlayer) {
        update { it.copy(jockeys = ArrayList(it.jockeys + jockey)) }
    }

    /**
     * レースの騎手を削除します。
     * @param jockey 削除する騎手
     */

    fun removeJockey(jockey: OfflinePlayer) {
        update { it.copy(jockeys = ArrayList(it.jockeys - jockey)) }
    }


    /**
     * レースのラップ数を取得します。
     * @return ラップ数
     */

    fun getLap(): Int {
        return config.lap
    }


    /**
     * 騎手と名前の置き換えを取得します。
     * @return 騎手と名前の置き換え
     */
    fun getReplacement(): HashMap<UUID, String> {
        return HashMap(config.replacement)
    }

    /**
     * 騎手と名前の置き換えを追加
     * @param uniqueId 騎手のUUID
     */

    fun addReplacement(uniqueId: UUID, replacement: String) {
        setReplacement(uniqueId, replacement)
    }

    /**
     * 騎手と名前の置き換えを削除
     * @param uniqueId 騎手のUUID
     */

    fun removeReplacement(uniqueId: UUID) {
        update { it.copy(replacement = HashMap(it.replacement - uniqueId)) }
    }


    fun deleteReplacement() {
        update { it.copy(replacement = hashMapOf()) }
    }

    /**
     * レースの騎手と馬のUUIDを取得します。
     * @return 騎手と馬のUUIDのMap
     */

    fun getHorse(): HashMap<UUID, UUID> {
        return HashMap(config.horse)
    }

    /**
     * レースに出走する馬を削除します。
     * @param uniqueId 馬のUUID
     */

    fun removeHorse(uniqueId: UUID) {
        update { it.copy(horse = HashMap(it.horse - uniqueId)) }
    }

    /**
     * レースに出走する馬をすべて削除します。
     */

    fun deleteHorse() {
        update { it.copy(horse = hashMapOf()) }
    }

    /**
     * レースの競技場を設定します。
     * @param placeId 競技場
     */
    fun setPlaceId(placeId: IdentifiablePlaceId) {
        update { it.copy(placeId = placeId) }
    }

    /**
     * レースのLapを設定します。
     * @param lap Lap
     */

    fun setLap(lap: Int) {
        update { it.copy(lap = lap) }
    }

    /**
     * 騎手と名前の置き換えを設定します。
     * @param player 騎手
     * @param replacement 置き換える名前
     */

    fun setReplacement(player: UUID, replacement: String) {
        update { it.copy(replacement = HashMap(it.replacement + (player to replacement))) }
    }

    /**
     * 騎手と馬のUUIDを設定します。
     * @param player 騎手
     * @param horse 馬
     */

    fun setHorse(player: UUID, horse: UUID) {
        update { it.copy(horse = HashMap(it.horse + (player to horse))) }
    }

    /**
     * Changes the cached config in one atomic step and saves it. Collections are copied, never mutated in place,
     * because a pending save may be serializing the old config on another thread.
     */
    private fun update(change: (RaceConfig) -> RaceConfig) {
        raceConfig.computeIfPresent(key) { _, config -> change(config) }
        save()
    }

    /**
     * レースのコンフィグを保存します。
     */
    private fun save() {
        plugin.launch {
            // The cache is read at write time so the newest config is written; bet settings and pool money belong to
            // BetManager, so they are kept from the file. Nothing is written once the race was deleted.
            RaceUtils.updateRaceConfig(raceId) { file -> raceConfig[key]?.copy(betConfig = file.betConfig) }
        }
    }

    companion object {
        // Plain race id -> race config, shared by every RaceManager of that race. Its betConfig is not kept current.
        private val raceConfig = ConcurrentHashMap<String, RaceConfig>()

        /**
         * Whether a player manages the race: its owner or one of its staff.
         * @param config the race's config
         * @param player the player
         */
        fun isStaff(config: RaceConfig, player: OfflinePlayer): Boolean =
            player in config.staff || player == config.owner

        /**
         * Drops the cached config of a race whose file was created or deleted, so the next RaceManager reads it.
         * @param raceId the race
         */
        internal fun forget(raceId: IdentifiableRaceId) {
            raceConfig.remove(raceId.raceId)
        }
    }


}
