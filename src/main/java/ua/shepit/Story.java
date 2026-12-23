package ua.shepit;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.UUID;

/** Прогрес історії, зберігається разом зі світом. */
public class Story extends SavedData {
    long start = -1;
    int trust, trustDay, whispers;
    boolean joined, gone;
    UUID friend;

    static Story get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(Story::load, Story::new, "shepit_story");
    }

    static Story load(CompoundTag t) {
        Story s = new Story();
        s.start = t.getLong("start");
        s.trust = t.getInt("trust");
        s.trustDay = t.getInt("trustDay");
        s.whispers = t.getInt("whispers");
        s.joined = t.getBoolean("joined");
        s.gone = t.getBoolean("gone");
        if (t.hasUUID("friend")) s.friend = t.getUUID("friend");
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        t.putLong("start", start);
        t.putInt("trust", trust);
        t.putInt("trustDay", trustDay);
        t.putInt("whispers", whispers);
        t.putBoolean("joined", joined);
        t.putBoolean("gone", gone);
        if (friend != null) t.putUUID("friend", friend);
        return t;
    }
}
