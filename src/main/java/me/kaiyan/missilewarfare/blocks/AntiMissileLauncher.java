package me.kaiyan.missilewarfare.blocks;

import io.github.thebusybiscuit.slimefun5.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun5.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun5.core.handlers.BlockDispenseHandler;
import io.github.thebusybiscuit.slimefun5.core.handlers.BlockPlaceHandler;
import me.kaiyan.missilewarfare.MissileWarfare;
import me.kaiyan.missilewarfare.missiles.MissileController;
import me.kaiyan.missilewarfare.util.Messages;
import me.kaiyan.missilewarfare.util.VariantsAPI;
import me.mrCookieSlime.CSCoreLibPlugin.Configuration.Config;
import me.mrCookieSlime.Slimefun.Objects.handlers.BlockTicker;
import org.bukkit.Material;
import io.github.thebusybiscuit.slimefun5.libraries.xseries.XMaterial;
import io.github.thebusybiscuit.slimefun5.utils.compatibility.InventoryCompat;
import me.kaiyan.missilewarfare.util.MaterialCompat;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Dispenser;
import org.bukkit.block.TileState;
import me.kaiyan.missilewarfare.util.BlockDataCompat;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import javax.annotation.Nonnull;
import java.util.List;

/**
 * A Slimefun block that automatically detects incoming ground missiles
 * and fires anti-air missiles to intercept them.
 *
 * @author MissileWarfare contributors
 */
public class AntiMissileLauncher extends SlimefunItem {
    public final int range = 40000;

    /**
     * Creates a new anti-missile launcher block.
     *
     * @param itemGroup  the item group this item belongs to
     * @param item       the Slimefun item stack
     * @param recipeType the recipe type
     * @param recipe     the crafting recipe
     */
    public AntiMissileLauncher(@Nonnull ItemGroup itemGroup, @Nonnull SlimefunItemStack item,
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
                    Messages.send(event.getPlayer(), "launcher.antiair-created", "Created Anti Missile Launcher");
                } else {
                    Messages.send(event.getPlayer(), "launcher.antiair-failure", "Missing Obsidian Below Launcher");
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
                if (!block.isBlockPowered()) {
                    List<MissileController> missiles = MissileWarfare.activemissiles;
                    MissileController locked = null;
                    if (!missiles.isEmpty()) {
                        for (MissileController missile : missiles) {
                            if (block.getLocation().distanceSquared(missile.pos.toLocation(missile.world)) < range && missile.isgroundmissile) {
                                locked = missile;
                                break;
                            }
                        }
                    }
                    state.update();
                    try {
                        if (locked != null && cont.get(new NamespacedKey(MissileWarfare.getInstance(), "timesincelastshot"), PersistentDataType.INTEGER) <= System.currentTimeMillis()) {
                            cont.set(new NamespacedKey(MissileWarfare.getInstance(), "timesincelastshot"), PersistentDataType.INTEGER, (int) System.currentTimeMillis() + 1000);
                            fireMissile((Dispenser) block.getState(), locked);
                        }
                    } catch (NullPointerException e) {
                        cont.set(new NamespacedKey(MissileWarfare.getInstance(), "timesincelastshot"), PersistentDataType.INTEGER, Integer.MIN_VALUE);
                        state.update();
                    }
                }
            }
        });
    }

    private void blockDispense(BlockDispenseEvent event, Dispenser dispenser, Block block, SlimefunItem item) {
        event.setCancelled(true);
    }

    /**
     * Fires an anti-air missile at the specified target missile.
     *
     * @param disp   the dispenser block acting as the launcher
     * @param target the missile controller to intercept
     */
    public void fireMissile(@Nonnull Dispenser disp, @Nonnull MissileController target) {
        Inventory inventory = disp.getInventory();
        int missileSlot = VariantsAPI.getOtherFirstMissileSlot(inventory, SlimefunItem.getById("ANTIAIRMISSILE"));
        if (missileSlot >= 0) {
            InventoryCompat.consumeSlot(inventory, missileSlot, 1, false);
            MissileController missile = new MissileController(false, disp.getBlock().getLocation().add(new Vector(0.5, 1.35, 0.5)).toVector(), new Vector(0, 0, 0), 8, disp.getWorld(), 3, 0, 0, new Vector(0, 0, 0));
            missile.FireMissileAtMissile(target);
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

