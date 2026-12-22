package me.kaiyan.missilewarfare;

import javax.annotation.Nonnull;

import org.bukkit.plugin.java.JavaPlugin;

import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;

/**
 * The oldest Slimefun this addon runs on. On an older one its items call what is not there, and Slimefun 5.3.3 deletes
 * a machine that fails four times, contents included.
 */
final class RequiredSlimefun {

    private static final String OLDEST_VERSION = "5.3.3.1";

    /** Came with that version, and is looked for because a Slimefun built from source need not number itself. */
    private static final String CLASS_NEW_IN_IT = "io.github.thebusybiscuit.slimefun5.core.services.localization.AddonMessageService";

    private RequiredSlimefun() {}

    static boolean isPresent() {
        try {
            Class.forName(CLASS_NEW_IN_IT, false, RequiredSlimefun.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException tooOld) {
            return false;
        }
    }

    /** Disables the addon, which must register nothing after this, and says why in the log. */
    static void disable(@Nonnull JavaPlugin addon) {
        String name = addon.getName();
        addon.getLogger().severe(name + " needs Slimefun " + OLDEST_VERSION + " or newer, but this server runs " + Slimefun.getVersion()
            + ". " + name + " stays disabled. Update Slimefun before players join, or they lose the researches of " + name + ", then restart the server."
            + " Until then do not break or place the machines and blocks of " + name
            + ": for now they are plain blocks, so breaking one loses it with its contents, and one placed now stays plain.");
        addon.getServer().getPluginManager().disablePlugin(addon);
    }
}
