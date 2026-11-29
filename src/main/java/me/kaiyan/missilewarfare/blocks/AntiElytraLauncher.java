package me.kaiyan.missilewarfare.blocks;

import io.github.thebusybiscuit.slimefun5.api.events.PlayerRightClickEvent;
import io.github.thebusybiscuit.slimefun5.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun5.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun5.core.handlers.BlockDispenseHandler;
import io.github.thebusybiscuit.slimefun5.core.handlers.BlockPlaceHandler;
import io.github.thebusybiscuit.slimefun5.core.handlers.BlockUseHandler;
import me.kaiyan.missilewarfare.MissileWarfare;
import me.kaiyan.missilewarfare.missiles.ElytraMissileController;
import me.kaiyan.missilewarfare.util.PlayerID;
import me.kaiyan.missilewarfare.util.Messages;
import me.kaiyan.missilewarfare.util.VariantsAPI;
import me.mrCookieSlime.CSCoreLibPlugin.Configuration.Config;
import me.mrCookieSlime.Slimefun.Objects.handlers.BlockTicker;
import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.ComponentBuilder;
import org.bukkit.Material;
import io.github.thebusybiscuit.slimefun5.libraries.xseries.XMaterial;
import io.github.thebusybiscuit.slimefun5.utils.compatibility.InventoryCompat;
import me.kaiyan.missilewarfare.util.MaterialCompat;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Dispenser;
import org.bukkit.block.TileState;
import me.kaiyan.missilewarfare.util.BlockDataCompat;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import javax.annotation.Nonnull;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * A Slimefun block that automatically detects and fires anti-elytra missiles
 * at players flying with elytras within range.
 *
 * @author MissileWarfare contributors
 */
public class AntiElytraLauncher extends SlimefunItem {
    public final int range = 490000;

    /**
     * Creates a new anti-elytra launcher block.
     *
     * @param itemGroup  the item group this item belongs to
     * @param item       the Slimefun item stack
     * @param recipeType the recipe type
     * @param recipe     the crafting recipe
     */
    public AntiElytraLauncher(@Nonnull ItemGroup itemGroup, @Nonnull SlimefunItemStack item,
                              @Nonnull RecipeType recipeType, @Nonnull ItemStack[] recipe) {
        super(itemGroup, item, recipeType, recipe);
    }

    @Override
    public void preRegister() {
        BlockPlaceHandler blockPlaceHandler = new BlockPlaceHandler(false) {
            @Override
            public void onPlayerPlace(BlockPlaceEvent event) {
                BlockDataCompat.setFacing(event.getBlockPlaced(), BlockFace.UP);
                Block block = event.getBlockPlaced();
                if (correctlyBuilt(block)) {
                    Messages.send(event.getPlayer(), "launcher.antielytra-created", "Created Anti Elytra Launcher");
                } else {
                    Messages.send(event.getPlayer(), "launcher.antielytra-failure", "Missing Obsidian Below Launcher");
                }
            }
        };
        addItemHandler(blockPlaceHandler);

        BlockDispenseHandler blockDispenseHandler = this::blockDispense;
        addItemHandler(blockDispenseHandler);

        addItemHandler(new BlockTicker() {

            @Override
            public boolean isSynchronized() {
                return true;
            }

            @Override
            public void tick(Block block, SlimefunItem slimefunItem, Config config) {
                TileState state = (TileState) block.getState();
                PersistentDataContainer cont = state.getPersistentDataContainer();
                Player locked = null;
                if (!block.isBlockPowered()) {
                    Collection<? extends Player> missiles = MissileWarfare.getInstance().getServer().getOnlinePlayers();
                    if (!missiles.isEmpty()) {
                        for (Player player : missiles) {
                            if (block.getLocation().getWorld() == player.getLocation().getWorld()) {
                                if (block.getLocation().distanceSquared(player.getLocation()) < range) {
                                    if (player.isGliding() && !PlayerID.targets.contains(player)) {
                                        List<OfflinePlayer> ignore = PlayerID.players.get(cont.get(new NamespacedKey(MissileWarfare.getInstance(), "groupid"), PersistentDataType.STRING));
                                        if (ignore == null) {
                                            locked = player;
                                            break;
                                        } else if (ignore.contains(player)) {
                                            locked = player;
                                            break;
                                        }
                                    }
                                }
                            }
                        }
                    }
                    state.update();
                    if (locked != null) {
                        UUID playerUUID = locked.getUniqueId();
                        PlayerID.targets.add(MissileWarfare.getInstance().getServer().getPlayer(playerUUID));

                        Player finalLocked = locked;
                        finalLocked.spigot().sendMessage(ChatMessageType.ACTION_BAR, new ComponentBuilder(Messages.get(finalLocked, "elytra.locking", "!!!MISSILE LOCKING ON!!!")).color(ChatColor.RED).create());
                        new BukkitRunnable() {
                            @Override
                            public void run() {
                                Player player = MissileWarfare.getInstance().getServer().getPlayer(playerUUID);
                                if (player == null) {
                                    PlayerID.targets = new ArrayList<>();
                                    return;
                                }
                                if (player.isGliding()) {
                                    finalLocked.spigot().sendMessage(ChatMessageType.ACTION_BAR, new ComponentBuilder(Messages.get(finalLocked, "elytra.locked", "!!!MISSILE LOCKED ON!!!")).color(ChatColor.DARK_RED).create());
                                    fireMissile((Dispenser) block.getState(), MissileWarfare.getInstance().getServer().getPlayer(playerUUID));
                                } else if (player.isInsideVehicle()) {
                                    if (!player.getVehicle().isOnGround()) {
                                        finalLocked.spigot().sendMessage(ChatMessageType.ACTION_BAR, new ComponentBuilder(Messages.get(finalLocked, "elytra.locked", "!!!MISSILE LOCKED ON!!!")).color(ChatColor.DARK_RED).create());
                                        fireMissile((Dispenser) block.getState(), MissileWarfare.getInstance().getServer().getPlayer(playerUUID));
                                    }
                                }
                            }
                        }.runTaskLater(MissileWarfare.getInstance(), 80);
                    }
                }
            }
        });

        BlockUseHandler blockUseHandler = this::onBlockRightClick;
        addItemHandler(blockUseHandler);
    }

    private void onBlockRightClick(PlayerRightClickEvent event) {
        if (SlimefunItem.getByItem(event.getItem()) == SlimefunItem.getById("PLAYERLIST")) {
            event.cancel();
            TileState state = (TileState) event.getClickedBlock().get().getState();
            PersistentDataContainer cont = state.getPersistentDataContainer();
            cont.set(new NamespacedKey(MissileWarfare.getInstance(), "groupid"), PersistentDataType.STRING, event.getItem().getItemMeta().getPersistentDataContainer().get(new NamespacedKey(MissileWarfare.getInstance(), "id"), PersistentDataType.STRING));
            state.update();
        }
    }

    private void blockDispense(BlockDispenseEvent event, Dispenser dispenser, Block block, SlimefunItem item) {
        event.setCancelled(true);
    }

    /**
     * Fires an anti-elytra missile at the specified target player.
     *
     * @param disp   the dispenser block acting as the launcher
     * @param target the player to target
     */
    public void fireMissile(@Nonnull Dispenser disp, @Nonnull Player target) {
        Inventory inventory = disp.getInventory();
        int missileSlot = VariantsAPI.getOtherFirstMissileSlot(inventory, SlimefunItem.getById("ANTIELYTRAMISSILE"));
        if (missileSlot >= 0) {
            InventoryCompat.consumeSlot(inventory, missileSlot, 1, false);
            ElytraMissileController missile = new ElytraMissileController(5, 2.5f, disp.getBlock().getLocation().add(new Vector(0.5, 1.5, 0.5)).toVector(), disp.getWorld(), target);
            missile.FireMissile(target);
        } else {
            PlayerID.targets.remove(target);
        }
    }

    /**
     * Checks whether the launcher block is correctly built on obsidian.
     *
     * @param block the launcher block
     * @return {@code true} if an obsidian block is below
     */
    public boolean correctlyBuilt(@Nonnull Block block) {
        return block.getRelative(BlockFace.DOWN).getType() == MaterialCompat.safe(XMaterial.OBSIDIAN);
    }
}

