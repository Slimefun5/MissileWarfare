package me.kaiyan.missilewarfare.blocks;

import io.github.thebusybiscuit.slimefun5.api.events.PlayerRightClickEvent;
import io.github.thebusybiscuit.slimefun5.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun5.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun5.core.handlers.BlockDispenseHandler;
import io.github.thebusybiscuit.slimefun5.core.handlers.BlockPlaceHandler;
import io.github.thebusybiscuit.slimefun5.core.handlers.BlockUseHandler;
import me.kaiyan.missilewarfare.items.MissileClass;
import me.kaiyan.missilewarfare.MissileWarfare;
import me.kaiyan.missilewarfare.missiles.MissileController;
import me.kaiyan.missilewarfare.util.Messages;
import me.kaiyan.missilewarfare.util.VariantsAPI;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import io.github.thebusybiscuit.slimefun5.libraries.xseries.XMaterial;
import io.github.thebusybiscuit.slimefun5.utils.compatibility.InventoryCompat;
import me.kaiyan.missilewarfare.util.MaterialCompat;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Dispenser;
import org.bukkit.block.TileState;
import me.kaiyan.missilewarfare.util.BlockDataCompat;
import org.bukkit.conversations.Conversation;
import org.bukkit.conversations.ConversationContext;
import org.bukkit.conversations.ConversationFactory;
import org.bukkit.conversations.Prompt;
import org.bukkit.conversations.StringPrompt;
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
import java.util.Objects;

/**
 * A Slimefun block that serves as a ground-to-ground missile launcher,
 * allowing players to set coordinates and fire missiles via dispensers.
 *
 * @author MissileWarfare contributors
 */
public class GroundMissileLauncher extends SlimefunItem {

    /**
     * Creates a new ground missile launcher block.
     *
     * @param itemGroup  the item group this item belongs to
     * @param item       the Slimefun item stack
     * @param recipeType the recipe type
     * @param recipe     the crafting recipe
     */
    public GroundMissileLauncher(@Nonnull ItemGroup itemGroup, @Nonnull SlimefunItemStack item,
                                 @Nonnull RecipeType recipeType, @Nonnull ItemStack[] recipe) {
        super(itemGroup, item, recipeType, recipe);
    }

    @Override
    public void preRegister() {
        BlockPlaceHandler blockPlaceHandler = new BlockPlaceHandler(false) {
            @Override
            public void onPlayerPlace(BlockPlaceEvent event) {
                World world = event.getBlock().getWorld();
                Block below = world.getBlockAt(event.getBlock().getLocation().subtract(new Vector(0, 1, 0)));
                BlockDataCompat.setFacing(event.getBlockPlaced(), BlockFace.UP);
                if (below.getType() == MaterialCompat.safe(XMaterial.GREEN_CONCRETE)) {
                    Messages.send(event.getPlayer(), "launcher.ground-created", "Created Small Launcher!");
                    TileState state = (TileState) event.getBlockPlaced().getState();
                    PersistentDataContainer cont = state.getPersistentDataContainer();

                    cont.set(new NamespacedKey(MissileWarfare.getInstance(), "canfire"), PersistentDataType.INTEGER, 1);
                    state.update();
                } else {
                    Messages.send(event.getPlayer(), "launcher.ground-failure", "Below Block is type: {type} It needs Type GREEN_CONCRETE",
                            line -> line.replace("{type}", below.getType().name()));
                }
            }
        };
        addItemHandler(blockPlaceHandler);

        BlockUseHandler blockUseHandler = this::onBlockRightClick;
        addItemHandler(blockUseHandler);

        BlockDispenseHandler blockDispenseHandler = this::blockDispense;
        addItemHandler(blockDispenseHandler);
    }

    private void blockDispense(BlockDispenseEvent blockDispenseEvent, Dispenser dispenser, Block block, SlimefunItem slimefunItem) {
        blockDispenseEvent.setCancelled(true);

        TileState state = (TileState) dispenser.getBlock().getState();
        PersistentDataContainer cont = state.getPersistentDataContainer();

        if (cont.has(new NamespacedKey(MissileWarfare.getInstance(), "canfire"), PersistentDataType.INTEGER) && cont.get(new NamespacedKey(MissileWarfare.getInstance(), "canfire"), PersistentDataType.INTEGER) != 1) {
            String location = dispenser.getBlock().getLocation().toVector().toString();
            for (Player viewer : MissileWarfare.getInstance().getServer().getOnlinePlayers()) {
                Messages.send(viewer, "launcher.cannot-fire-no-concrete",
                        "Missile at %location% is unable to fire: missing GREEN_CONCRETE below",
                        line -> line.replace("%location%", location));
            }
        }

        new BukkitRunnable() {
            @Override
            public void run() {
                if (dispenser.getBlock().getRelative(BlockFace.DOWN).getType() == MaterialCompat.safe(XMaterial.GREEN_CONCRETE)) {
                    fireMissile(dispenser);
                }
            }
        }.runTaskLater(MissileWarfare.getInstance(), 1);
    }

    private void onBlockRightClick(PlayerRightClickEvent event) {
        if (event.getItem().getType() == MaterialCompat.safe(XMaterial.STICK)) {
            event.cancel();
            TileState state = (TileState) Objects.requireNonNull(event.getInteractEvent().getClickedBlock()).getState();
            PersistentDataContainer cont = state.getPersistentDataContainer();
            try {
                if (event.getPlayer().isSneaking()) {
                    int[] coords = cont.get(new NamespacedKey(MissileWarfare.getInstance(), "coords"), PersistentDataType.INTEGER_ARRAY);
                    float dist = (float) new Vector(coords[0], 0, coords[1]).distance(new Vector(event.getInteractEvent().getClickedBlock().getX(), 0, event.getInteractEvent().getClickedBlock().getY()));
                    Messages.send(event.getPlayer(), "launcher.ground-coords", "The coords are: [{xcoord} , {ycoord}] And the DIST is: {dist}",
                            line -> line.replace("{xcoord}", String.valueOf(coords[0]))
                                    .replace("{ycoord}", String.valueOf(coords[1]))
                                    .replace("{dist}", String.valueOf(dist)));
                    return;
                }
            } catch (NullPointerException e) {
                cont.set(new NamespacedKey(MissileWarfare.getInstance(), "coords"), PersistentDataType.INTEGER_ARRAY, new int[]{0, 0});
                state.update();
                Messages.send(event.getPlayer(), "launcher.ground-setup", "Setup launcher, right click again to set coordinates!",
                        line -> ChatColor.GREEN + line);
            }
            try {
                Prompt askCoordY = new StringPrompt() {
                    @Override
                    public String getPromptText(ConversationContext conversationContext) {
                        return Messages.get(Messages.viewer(conversationContext.getForWhom()),
                                "launcher.ask-coordinate-z", "Input Coordinates Z, Input exit to cancel");
                    }

                    @Override
                    public Prompt acceptInput(ConversationContext conversationContext, String s) {
                        try {
                            cont.set(new NamespacedKey(MissileWarfare.getInstance(), "coords"), PersistentDataType.INTEGER_ARRAY, new int[]{cont.get(new NamespacedKey(MissileWarfare.getInstance(), "coords"), PersistentDataType.INTEGER_ARRAY)[0], Integer.parseInt(s)});
                        } catch (NumberFormatException e) {
                            Messages.sendRaw(conversationContext.getForWhom(), "launcher.not-a-number", "NOT A INTEGER NUMBER (No decimals)");
                            state.update();
                            return END_OF_CONVERSATION;
                        }
                        conversationContext.getForWhom().sendRawMessage("Z: " + Integer.parseInt(s));
                        state.update();
                        return END_OF_CONVERSATION;
                    }
                };
                Prompt askCoordX = new StringPrompt() {
                    @Override
                    public String getPromptText(ConversationContext conversationContext) {
                        return Messages.get(Messages.viewer(conversationContext.getForWhom()),
                                "launcher.ask-coordinate-x", "Input Coordinates X, Input exit to cancel");
                    }

                    @Override
                    public Prompt acceptInput(ConversationContext conversationContext, String s) {
                        try {
                            cont.set(new NamespacedKey(MissileWarfare.getInstance(), "coords"), PersistentDataType.INTEGER_ARRAY, new int[]{Integer.parseInt(s), 0});
                        } catch (NumberFormatException e) {
                            Messages.sendRaw(conversationContext.getForWhom(), "launcher.not-a-coordinate", "NOT A COORD");
                            state.update();
                            return END_OF_CONVERSATION;
                        }
                        conversationContext.getForWhom().sendRawMessage("X: " + Integer.parseInt(s));
                        return askCoordY;
                    }
                };

                ConversationFactory cf = new ConversationFactory(MissileWarfare.getInstance());
                Conversation conversation = cf.withFirstPrompt(askCoordX)
                        .withLocalEcho(false)
                        .withEscapeSequence("exit")
                        .withTimeout(20)
                        .buildConversation(event.getPlayer());
                conversation.begin();
            } catch (NullPointerException e) {
                state.update();
            }
        } else if (event.getItem().getType() == MaterialCompat.safe(XMaterial.BLAZE_ROD)) {
            event.cancel();
            TileState state = (TileState) Objects.requireNonNull(event.getInteractEvent().getClickedBlock()).getState();
            PersistentDataContainer cont = state.getPersistentDataContainer();

            try {
                Prompt askCruiseAlt = new StringPrompt() {
                    @Override
                    public String getPromptText(ConversationContext conversationContext) {
                        return Messages.get(Messages.viewer(conversationContext.getForWhom()),
                                "launcher.ask-cruise-altitude", "Input Cruise Altitude, Input exit to cancel");
                    }

                    @Override
                    public Prompt acceptInput(ConversationContext conversationContext, String s) {
                        try {
                            cont.set(new NamespacedKey(MissileWarfare.getInstance(), "alt"), PersistentDataType.INTEGER, Integer.valueOf(s));
                        } catch (NumberFormatException e) {
                            Messages.sendRaw(conversationContext.getForWhom(), "launcher.not-a-number", "NOT A INTEGER NUMBER (No decimals)");
                            state.update();
                            return END_OF_CONVERSATION;
                        }
                        Messages.sendRaw(conversationContext.getForWhom(), "launcher.cruise-altitude", "Cruise Alt: ",
                                line -> line + Integer.parseInt(s));
                        state.update();
                        return END_OF_CONVERSATION;
                    }
                };
                ConversationFactory cf = new ConversationFactory(MissileWarfare.getInstance());
                Conversation conversation = cf.withFirstPrompt(askCruiseAlt)
                        .withLocalEcho(false)
                        .withEscapeSequence("exit")
                        .withTimeout(20)
                        .buildConversation(event.getPlayer());
                conversation.begin();
            } catch (NullPointerException e) {
                state.update();
            }
        } else if (SlimefunItem.getByItem(event.getItem()) == SlimefunItem.getById("PLAYERLIST")) {
            event.cancel();
            TileState state = (TileState) event.getClickedBlock().get().getState();
            state.update();
        }
    }

    /**
     * Fires a missile from the given dispenser using the first available missile item.
     *
     * @param disp the dispenser block acting as the launcher
     */
    public void fireMissile(@Nonnull Dispenser disp) {
        Inventory inventory = disp.getInventory();
        int missileSlot = VariantsAPI.getFirstMissileSlot(inventory);
        ItemStack missileitem = missileSlot >= 0 ? inventory.getItem(missileSlot) : null;
        int type = VariantsAPI.getIntTypeFromSlimefunitem(SlimefunItem.getByItem(missileitem));

        MissileClass missile = VariantsAPI.missileStatsFromType(type);
        boolean fired = fireMissile(disp, missile);
        if (fired) {
            InventoryCompat.consumeSlot(inventory, missileSlot, 1, false);
        }
    }

    /**
     * Fires a missile with the given stats from the dispenser toward stored coordinates.
     *
     * @param disp    the dispenser block acting as the launcher
     * @param missile the missile class stats to use
     * @return {@code true} if the missile was successfully fired
     */
    public boolean fireMissile(@Nonnull Dispenser disp, @Nonnull MissileClass missile) {
        TileState state = (TileState) disp.getBlock().getState();
        PersistentDataContainer cont = state.getPersistentDataContainer();
        int[] coords = cont.get(new NamespacedKey(MissileWarfare.getInstance(), "coords"), PersistentDataType.INTEGER_ARRAY);
        Integer alt = cont.get(new NamespacedKey(MissileWarfare.getInstance(), "alt"), PersistentDataType.INTEGER);
        if (coords == null) {
            String location = new Vector(disp.getBlock().getLocation().getX(), disp.getBlock().getLocation().getY(), disp.getBlock().getLocation().getZ()).toString();
            for (Player viewer : MissileWarfare.getInstance().getServer().getOnlinePlayers()) {
                Messages.send(viewer, "launcher.cannot-fire-invalid-coords",
                        "Missile cannot fire at %location%: invalid coordinates!",
                        line -> line.replace("%location%", location));
            }
            return false;
        } else if (VariantsAPI.isInRange((int) disp.getLocation().distanceSquared(new Vector(coords[0], 0, coords[1]).toLocation(disp.getWorld())), missile.type)) {
            String location = disp.getBlock().getLocation().toString();
            for (Player viewer : MissileWarfare.getInstance().getServer().getOnlinePlayers()) {
                Messages.send(viewer, "launcher.cannot-fire-out-of-range",
                        "Missile cannot fire at %location%: target out of distance!",
                        line -> line.replace("%location%", location));
            }
            return false;
        }
        if (alt == null) {
            alt = 120;
        }
        if (MissileWarfare.plugin.getConfig().getBoolean("logging.logMissileShots")) {
            try {
                Player result = null;
                double lastDistance = Double.MAX_VALUE;
                for (Player p : disp.getWorld().getPlayers()) {
                    double distance = disp.getLocation().distanceSquared(p.getLocation());
                    if (distance < lastDistance) {
                        lastDistance = distance;
                        result = p;
                    }
                }
                if (MissileWarfare.getInstance().getConfig().getBoolean("logging.broadcastMissileShots")) {
                    final String playername = result.getName();
                    new BukkitRunnable() {
                        @Override
                        public void run() {
                            String coords = disp.getBlock().getLocation().toVector().toString();
                            for (Player viewer : MissileWarfare.getInstance().getServer().getOnlinePlayers()) {
                                Messages.send(viewer, "launcher.missile-shot",
                                        "Missile shot! Launcher coords: %coords% Nearest player: %player%",
                                        line -> line.replace("%coords%", coords).replace("%player%", playername));
                            }
                        }
                    }.runTaskLater(MissileWarfare.getInstance(), 20L * MissileWarfare.getInstance().getConfig().getLong("logging.waitTimeBeforeBroadcast"));
                }
            } catch (NullPointerException e) {
                MissileWarfare.getInstance().getLogger().warning("No Players online to log missile shot");
            }
        }
        MissileController _missile = new MissileController(true, disp.getBlock().getLocation().add(new Vector(0.5, 1.35, 0.5)).toVector(), new Vector(coords[0], 0, coords[1]), (float) missile.speed, disp.getBlock().getWorld(), missile.power, missile.accuracy, missile.type, alt);
        _missile.FireMissile();
        return true;
    }
}

