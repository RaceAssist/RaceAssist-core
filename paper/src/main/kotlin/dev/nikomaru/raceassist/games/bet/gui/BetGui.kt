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

package dev.nikomaru.raceassist.games.bet.gui

import java.text.NumberFormat
import com.github.shynixn.mccoroutine.bukkit.launch
import com.github.stefvanschie.inventoryframework.adventuresupport.ComponentHolder
import com.github.stefvanschie.inventoryframework.gui.GuiItem
import com.github.stefvanschie.inventoryframework.gui.type.ChestGui
import com.github.stefvanschie.inventoryframework.pane.StaticPane
import com.github.stefvanschie.inventoryframework.pane.util.Slot
import dev.nikomaru.raceassist.RaceAssist
import dev.nikomaru.raceassist.api.core.manager.PlaceBetsResult
import dev.nikomaru.raceassist.data.value.IdentifiableRaceId
import dev.nikomaru.raceassist.games.bet.BetUtils
import net.kyori.adventure.text.Component
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.OfflinePlayer
import org.bukkit.Sound
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.ItemMeta
import org.bukkit.inventory.meta.SkullMeta
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.UUID
import kotlin.math.abs
import dev.nikomaru.raceassist.utils.translation.Translations.sendTranslated
import dev.nikomaru.raceassist.utils.translation.Translations.translate
import net.kyori.adventure.text.minimessage.translation.Argument


class BetGui : KoinComponent {
    private var players: ArrayList<OfflinePlayer> = ArrayList()
    private var odds: HashMap<OfflinePlayer, Double> = HashMap()

    // Bet units chosen per jockey in this GUI; only the server thread touches it
    private val units = HashMap<UUID, Int>()

    // True while the accept button is placing the bets
    private var placing = false

    private val plugin: RaceAssist by inject()

    private lateinit var gui: ChestGui
    private lateinit var pane: StaticPane
    private lateinit var player: Player
    private lateinit var raceId: IdentifiableRaceId

    private val betManager by lazy { RaceAssist.api.getBetManager(raceId)!! }

    suspend fun openGui(player: Player, raceId: IdentifiableRaceId) {
        this.gui = ChestGui(5, ComponentHolder.of(player.translate("raceassist.gui.bet.title")))
        this.pane = StaticPane(9, 5)
        this.player = player
        this.raceId = raceId

        RaceAssist.api.getRaceManager(raceId)!!.getJockeys().forEach {
            players.add(it)
        }

        players.forEach {
            odds[it] = BetUtils.getOdds(raceId, it)
        }


        for (x in 0..8) {
            for (y in 0..4) {
                val none =
                    GuiItem(ItemStack(Material.LIGHT_GRAY_STAINED_GLASS_PANE)) { event -> event.isCancelled = true }
                pane.addItem(none, x, y)
            }
        }

        for (i in 0 until players.size) {
            pane.setOnClick { event ->
                event.isCancelled = true
            }

            //0-8 ten times up
            pane.addItem(stepButton(i, Material.RED_STAINED_GLASS_PANE, "raceassist.gui.bet.add_ten", 10), i, 0)

            //9-17 once up
            pane.addItem(stepButton(i, Material.PINK_STAINED_GLASS_PANE, "raceassist.gui.bet.add_one", 1), i, 1)

            //18-26 head
            pane.addItem(initHead(players[i]), i, 2)

            //27-35 once down
            pane.addItem(stepButton(i, Material.LIGHT_BLUE_STAINED_GLASS_PANE, "raceassist.gui.bet.remove_one", -1), i, 3)

            //36-44 ten times down
            pane.addItem(stepButton(i, Material.BLUE_STAINED_GLASS_PANE, "raceassist.gui.bet.remove_ten", -10), i, 4)

            pane.addItem(reset(), 8, 1)
            pane.addItem(accept(), 8, 3)
            pane.addItem(close(), 8, 4)
        }

        gui.addPane(Slot.fromXY(0, 0), pane)

        gui.show(player)
    }

    /** A button that changes the bet on the jockey in [column] by [delta] units, never below 0. */
    private fun stepButton(column: Int, material: Material, key: String, delta: Int): GuiItem {
        val button = ItemStack(material)
        val buttonMeta: ItemMeta = button.itemMeta
        buttonMeta.displayName(
            player.translate(key, Argument.numeric("amount", betManager.getBetUnit() * abs(delta)))
        )
        button.itemMeta = buttonMeta
        return GuiItem(button) { event ->
            val jockey = players[column]
            units[jockey.uniqueId] = ((units[jockey.uniqueId] ?: 0) + delta).coerceAtLeast(0)
            player.playSound(player.location, Sound.BLOCK_NOTE_BLOCK_BELL, 1f, 1.0f)
            // Replace the head in the pane, not only in the open inventory: gui.update() redraws from the pane
            pane.addItem(initHead(jockey), column, 2)
            gui.update()
            event.isCancelled = true
        }
    }

    private fun initHead(jockey: OfflinePlayer): GuiItem {
        val betUnit = betManager.getBetUnit()
        val bet = units[jockey.uniqueId] ?: 0
        val head = ItemStack(Material.PLAYER_HEAD, 1)
        val headMeta: SkullMeta = head.itemMeta as SkullMeta
        headMeta.owningPlayer = jockey
        headMeta.displayName(
            if (bet == 0) player.translate("raceassist.gui.bet.none", Argument.numeric("unit", betUnit))
            else player.translate("raceassist.gui.bet.current", Argument.numeric("unit", betUnit), Argument.numeric("amount", bet * betUnit))
        )

        val lore: ArrayList<Component> = arrayListOf()
        lore.add(player.translate("raceassist.gui.jockey.name", Argument.string("jockey", jockey.name.toString())))
        lore.add(player.translate("raceassist.gui.jockey.odds", Argument.string("odds", odds[jockey]?.let { NumberFormat.getInstance().format(it) }.toString())))
        headMeta.lore(lore)
        head.itemMeta = headMeta



        return GuiItem(head) { event ->
            event.isCancelled = true
        }
    }

    private fun accept(): GuiItem {
        val accept = ItemStack(Material.GREEN_WOOL)
        val acceptMeta: ItemMeta = accept.itemMeta
        acceptMeta.displayName(player.translate("raceassist.gui.confirm"))
        accept.itemMeta = acceptMeta
        val item = GuiItem(accept) {
            // placeBets suspends, so a second click could arrive before the first one is done and pay twice
            if (placing) return@GuiItem
            placing = true
            // Copy: the step buttons can still change the map while the bets are placed
            val chosen = units.toMap()
            plugin.launch {
                try {
                    when (betManager.placeBets(player, chosen)) {
                        PlaceBetsResult.NoMoney -> notice("raceassist.bet.not_enough_money")
                        PlaceBetsResult.NoBets -> notice("raceassist.bet.no_bets")
                        is PlaceBetsResult.Placed -> {
                            player.playSound(player.location, Sound.ENTITY_PLAYER_LEVELUP, 0.5f, 1f)
                            player.closeInventory()
                        }
                        // Betting closed or the jockeys changed while the GUI was open
                        else -> {
                            player.closeInventory()
                            player.sendTranslated("raceassist.bet.closed")
                        }
                    }
                } finally {
                    placing = false
                }
            }
        }
        return item
    }

    private fun reset(): GuiItem {
        val reset = ItemStack(Material.WHITE_WOOL)
        val resetMeta: ItemMeta = reset.itemMeta
        resetMeta.displayName(player.translate("raceassist.gui.reset"))
        reset.itemMeta = resetMeta

        return GuiItem(reset) { _ ->
            player.playSound(player.location, Sound.UI_BUTTON_CLICK, 1f, 1f)
            units.clear()

            for (i in 0 until players.size) {
                pane.addItem(initHead(players[i]), i, 2)
            }
            gui.update()
        }
    }

    private fun close(): GuiItem {
        val close = ItemStack(Material.RED_WOOL)
        val closeMeta: ItemMeta = close.itemMeta
        closeMeta.displayName(player.translate("raceassist.gui.cancel"))
        close.itemMeta = closeMeta

        return GuiItem(close) { _ ->
            player.closeInventory()
            player.playSound(player.location, Sound.UI_BUTTON_CLICK, 0.5f, 1f)
        }
    }

    /** Shows a barrier named by the translation [key] over the accept button for a second. */
    private fun notice(key: String) {
        val barrier = ItemStack(Material.BARRIER)
        val barrierMeta: ItemMeta = barrier.itemMeta
        barrierMeta.displayName(player.translate(key))
        barrier.itemMeta = barrierMeta
        pane.addItem(GuiItem(barrier) { event ->
            event.isCancelled = true
        }, 8, 3)
        gui.update()
        player.playSound(player.location, Sound.BLOCK_NOTE_BLOCK_DIDGERIDOO, 1f, 0.7f)

        Bukkit.getScheduler().runTaskLater(plugin, Runnable {
            pane.addItem(accept(), 8, 3)
            gui.update()
        }, 20)
    }
}
