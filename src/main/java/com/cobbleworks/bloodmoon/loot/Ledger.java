package com.cobbleworks.bloodmoon.loot;

import com.cobbleworks.bloodmoon.encounter.EnemyKind;
import com.cobbleworks.bloodmoon.event.RareEvent;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.inventory.Book;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

/** What a player has seen of the Blood Moon, kept with the player's own data and read as a book. */
public final class Ledger {

    private static final String NIGHTS = "nights";
    private static final String DRY = "dry_kills";

    public void recordKill(Player player, EnemyKind kind) { add(player, "kills_" + kind.key()); }
    public void recordEvent(Player player, RareEvent event) { add(player, "event_" + event.key()); }
    public void recordNight(Player player) { add(player, NIGHTS); }

    public void recordSignature(Player player, Signature signature) {
        add(player, "found_" + signature.key());
        if (signature.source() != null) {
            write(player, DRY, 0);
        }
    }

    int dryKills(Player player) { return read(player, DRY); }
    void countDryKill(Player player) { add(player, DRY); }

    private static void add(Player player, String name) { write(player, name, read(player, name) + 1); }

    private static int read(Player player, String name) {
        return player.getPersistentDataContainer().getOrDefault(key(name), PersistentDataType.INTEGER, 0);
    }

    private static void write(Player player, String name, int value) {
        player.getPersistentDataContainer().set(key(name), PersistentDataType.INTEGER, value);
    }

    private static NamespacedKey key(String name) { return new NamespacedKey("bloodmoon", name); }

    public void open(Player player) {
        List<Component> pages = new ArrayList<>();
        int kills = 0;
        for (EnemyKind kind : EnemyKind.values()) {
            kills += read(player, "kills_" + kind.key());
        }
        pages.add(title("Blood Moon Ledger").append(line("Nights survived", read(player, NIGHTS)))
            .append(line("Enemies slain", kills)).append(Component.newline())
            .append(note("Every page fills in once you have beaten what it is about.")));
        for (EnemyKind kind : EnemyKind.values()) {
            int slain = read(player, "kills_" + kind.key());
            Signature signature = Signature.of(kind);
            TextComponent.Builder page = Component.text().append(title(slain > 0 ? kind.title() : "???"));
            if (slain > 0) {
                page.append(line("Slain", slain));
            }
            page.append(note(hint(kind))).append(Component.newline()).append(Component.newline());
            page.append(keepsake(player, signature));
            pages.add(page.build());
        }
        for (RareEvent event : RareEvent.values()) {
            int seen = read(player, "event_" + event.key());
            Signature signature = switch (event) {
                case COVEN -> Signature.GRIMOIRE;
                case FIELD -> Signature.EFFIGY;
                case HUNT -> Signature.HUNTERS_HORN;
            };
            TextComponent.Builder page = Component.text().append(title(seen > 0 ? event.title() : "???"));
            if (seen > 0) {
                page.append(line("Survived", seen));
            }
            pages.add(page.append(note(event.hint())).append(Component.newline()).append(Component.newline())
                .append(keepsake(player, signature)).build());
        }
        player.openBook(Book.book(Component.text("Blood Moon Ledger"), Component.text("Cobbleworks"), pages));
    }

    private static Component keepsake(Player player, Signature signature) {
        int found = read(player, "found_" + signature.key());
        return found == 0 ? Component.text("Keepsake: not found yet", NamedTextColor.GRAY)
            : Component.text(signature.title() + " (" + found + ")", NamedTextColor.DARK_PURPLE)
                .append(Component.newline()).append(note(signature.lore()));
    }

    /** Clues rather than answers, readable before the first kill. */
    static String hint(EnemyKind kind) {
        return switch (kind) {
            case VAMPIRE -> "That bat follows you a little too closely. Hurt him while he drinks.";
            case CLOWN -> "Not every present is meant kindly. When he looks up, so should you.";
            case ZOMBIE -> "Strike while the earth still holds him, and again when he lies down.";
            case WITCH -> "Her hat always bends to the same side. Her reflections' do not.";
            case SCARECROW -> "He only walks when nobody watches. Look away from his face, not from him.";
            case GHOST -> "There is nobody inside until you bring a light.";
            case WEREWOLF -> "He leaps where you stand, not where you go.";
        };
    }

    private static Component title(String text) {
        return Component.text(text, NamedTextColor.DARK_RED, TextDecoration.BOLD).append(Component.newline()).append(Component.newline());
    }

    private static Component line(String name, int value) {
        return Component.text(name + ": " + value, NamedTextColor.BLACK).decoration(TextDecoration.BOLD, false).append(Component.newline());
    }

    private static Component note(String text) {
        return Component.text(text, NamedTextColor.DARK_GRAY).decoration(TextDecoration.BOLD, false);
    }
}
