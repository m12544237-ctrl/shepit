package ua.shepit;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractGlassBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.ServerChatEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerWakeUpEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Режисер: вирішує, коли і що відбувається. */
public class Director {
    static final String NAME = "Sashko_07";
    private record Line(String text, int[] ticks) {}
    private static final List<Line> QUEUE = new ArrayList<>();

    private int digTimer = 2400, digLeft, digGap;
    private BlockPos digAt;
    private int shadowTimer = 400, knockTimer = 600, chatTimer = 1200, knocks, knockGap;
    private BlockPos knockAt;

    static void say(String text, int delay) {
        QUEUE.add(new Line("<" + NAME + "> " + text, new int[]{delay}));
    }

    static int day(ServerLevel level, Story s) {
        long now = level.getDayTime() / 24000;
        if (s.start < 0) { s.start = now; s.setDirty(); }
        return (int) (now - s.start) + 1;
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        MinecraftServer server = e.getServer();
        flushChat(server);
        if (server.getPlayerList().getPlayers().isEmpty()) return;
        ServerPlayer p = server.getPlayerList().getPlayers().get(0);
        ServerLevel level = p.serverLevel();
        if (level.dimension() != Level.OVERWORLD || p.isSpectator()) return;

        Story s = Story.get(level);
        int day = day(level, s);
        long time = level.getDayTime() % 24000;
        boolean night = time > 13500 && time < 22500;
        boolean indoors = !level.canSeeSky(p.blockPosition().above());
        RandomSource r = level.random;

        // Силует: з першого дня
        if (--shadowTimer <= 0) {
            boolean ok = indoors && atWindow(level, p);
            if (!ok) ok = farAway(level, p);
            int base = day <= 5 ? 800 : 1200;
            shadowTimer = ok ? base + r.nextInt(700) : 100;
        }

        // Хтось копає під землею
        if (digLeft == 0 && --digTimer <= 0) startDig(level, p);
        if (digLeft > 0 && --digGap <= 0) {
            if (p.getXRot() > 70) {
                digLeft = 0; // дивишся під ноги - воно затихає
            } else {
                boolean broke = digLeft % 5 == 0;
                level.playSound(null, digAt, broke ? SoundEvents.STONE_BREAK : SoundEvents.STONE_HIT,
                        SoundSource.BLOCKS, 1f, 0.6f + r.nextFloat() * 0.2f);
                if (broke) digAt = digAt.above();
                digLeft--;
                digGap = broke ? 25 : 7;
            }
        }

        // Стуки у двері
        if (day >= 3 && night && indoors && knocks == 0 && --knockTimer <= 0) {
            knockAt = find(level, p.blockPosition(), 12, b -> b instanceof DoorBlock);
            if (knockAt != null) { knocks = 3; knockGap = 0; knockTimer = 2400 + r.nextInt(2400); }
            else knockTimer = 200;
        }
        if (knocks > 0 && --knockGap <= 0) {
            level.playSound(null, knockAt, Shepit.KNOCK.get(), SoundSource.AMBIENT, 1f, 0.9f + r.nextFloat() * 0.1f);
            knocks--;
            knockGap = 18;
        }

        // Гравець приєднується на 6 день
        if (day >= 6 && !s.joined && !night) join(level, p, s);

        if (s.joined && !s.gone) friendPhase(level, p, s, day, night);

        // Після зникнення: шепіт за спиною
        if (s.gone && --chatTimer <= 0) {
            whisper(level, p);
            s.whispers++;
            s.setDirty();
            if (s.whispers == 4) say("дякую, що впустив", 80);
            chatTimer = 1200 + r.nextInt(2400);
        }
    }

    private void friendPhase(ServerLevel level, ServerPlayer p, Story s, int day, boolean night) {
        var friend = level.getEntity(s.friend);
        if (friend == null) {
            if (p.tickCount % 200 == 0) spawnFriend(level, p, s);
            return;
        }
        if (p.tickCount % 200 == 0 && p.distanceTo(friend) < 6) { s.trust += 2; s.setDirty(); }

        // Він зрозумів, що ти йому довіряєш
        if (s.trustDay == 0 && ((day >= 8 && s.trust >= 100) || day >= 9)) {
            s.trustDay = day;
            s.setDirty();
            say("ти мені вже довіряєш, правда?", 40);
        }
        // Через два дні його ніде немає
        if (s.trustDay > 0 && day >= s.trustDay + 2 && !night) {
            friend.discard();
            s.gone = true;
            s.setDirty();
            system(level.getServer(), NAME + " покинув гру");
            chatTimer = 2400;
            return;
        }
        if (--chatTimer <= 0) {
            String[] calm = {"гарний світ. давно тут граєш?", "тримайся поруч, гаразд?", "дивно, я не пам'ятаю, як зайшов",
                    "ти теж бачив когось між деревами? мабуть здалося", "а в тебе вдома багато вікон"};
            String[] creepy = {"ти спиш на лівому боці", "я порахував твої двері", "не обертайся. просто так",
                    "я не стукав. я вже був усередині", "чому ти зачиняєшся від мене?", "вчора тебе було двоє"};
            String[] pool = s.trustDay > 0 ? creepy : calm;
            say(pool[level.random.nextInt(pool.length)], 1);
            chatTimer = 1800 + level.random.nextInt(1800);
        }
    }

    private void join(ServerLevel level, ServerPlayer p, Story s) {
        if (!spawnFriend(level, p, s)) return;
        s.joined = true;
        s.setDirty();
        system(level.getServer(), NAME + " приєднався до гри");
        say("о, тут хтось є?", 80);
        say("я думав, сервер пустий", 160);
        chatTimer = 1800;
    }

    private boolean spawnFriend(ServerLevel level, ServerPlayer p, Story s) {
        BlockPos pos = ground(level, p, 8 + level.random.nextInt(8), 180);
        if (pos == null) return false;
        FriendEntity f = Shepit.FRIEND.get().create(level);
        if (f == null) return false;
        f.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        f.setCustomName(Component.literal(NAME));
        f.setCustomNameVisible(true);
        s.friend = f.getUUID();
        s.setDirty();
        return level.addFreshEntity(f);
    }

    private boolean farAway(ServerLevel level, ServerPlayer p) {
        // збоку від погляду, щоб ти помітив його краєм ока
        for (int i = 0; i < 12; i++) {
            float side = (level.random.nextBoolean() ? 1 : -1) * (25 + level.random.nextInt(30));
            BlockPos pos = ground(level, p, 18 + level.random.nextInt(22), side);
            if (pos != null && Math.abs(pos.getY() - p.getY()) < 12) return shadow(level, p, pos, 10);
        }
        return false;
    }

    private void startDig(ServerLevel level, ServerPlayer p) {
        var r = level.random;
        digAt = p.blockPosition().offset(r.nextInt(7) - 3, -7, r.nextInt(7) - 3);
        digLeft = 25;
        digGap = 0;
        digTimer = 1800 + r.nextInt(2400);
    }

    private boolean atWindow(ServerLevel level, ServerPlayer p) {
        BlockPos glass = find(level, p.blockPosition(), 8, b -> b instanceof AbstractGlassBlock || b instanceof IronBarsBlock);
        if (glass == null) return false;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos out = glass.relative(d, 2);
            if (out.distSqr(p.blockPosition()) <= glass.distSqr(p.blockPosition())) continue;
            for (int dy = 0; dy >= -3; dy--) {
                BlockPos at = out.above(dy);
                if (free(level, at) && level.canSeeSky(at)) return shadow(level, p, at, 3);
            }
        }
        return false;
    }

    private boolean shadow(ServerLevel level, LivingEntity p, BlockPos pos, double vanish) {
        ShadowEntity sh = Shepit.SHADOW.get().create(level);
        if (sh == null) return false;
        sh.vanishDistance = vanish;
        sh.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        Util.face(sh, p);
        return level.addFreshEntity(sh);
    }

    private static BlockPos ground(ServerLevel level, ServerPlayer p, int dist, float angle) {
        double a = Math.toRadians(p.getYRot() + angle);
        int x = (int) Math.floor(p.getX() - Math.sin(a) * dist);
        int z = (int) Math.floor(p.getZ() + Math.cos(a) * dist);
        if (!level.hasChunk(x >> 4, z >> 4)) return null;
        BlockPos pos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        return free(level, pos) ? pos : null;
    }

    private static boolean free(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                && !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()
                && level.getFluidState(pos).isEmpty();
    }

    private static BlockPos find(ServerLevel level, BlockPos c, int radius, Predicate<Block> test) {
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos b : BlockPos.betweenClosed(c.offset(-radius, -2, -radius), c.offset(radius, 3, radius)))
            if (test.test(level.getBlockState(b).getBlock())) found.add(b.immutable());
        return found.isEmpty() ? null : found.get(level.random.nextInt(found.size()));
    }

    private static void whisper(ServerLevel level, ServerPlayer p) {
        var back = p.getLookAngle().scale(-3);
        SoundEvent sound = Shepit.WHISPER.get();
        level.playSound(null, p.getX() + back.x, p.getEyeY(), p.getZ() + back.z, sound, SoundSource.AMBIENT,
                0.8f, 0.85f + level.random.nextFloat() * 0.2f);
    }

    private static void system(MinecraftServer server, String text) {
        server.getPlayerList().broadcastSystemMessage(Component.literal(text).withStyle(ChatFormatting.YELLOW), false);
    }

    private static void flushChat(MinecraftServer server) {
        QUEUE.removeIf(line -> {
            if (--line.ticks()[0] > 0) return false;
            server.getPlayerList().broadcastSystemMessage(Component.literal(line.text()), false);
            return true;
        });
    }

    @SubscribeEvent
    public void chat(ServerChatEvent e) {
        ServerPlayer p = e.getPlayer();
        Story s = Story.get(p.server.overworld());
        if (!s.joined || s.gone) return;
        String m = e.getRawText().toLowerCase();
        boolean c = s.trustDay > 0;
        String backup = m.contains("привіт") ? (c ? "ми вже віталися. багато разів" : "привіт! я Сашко")
                : m.contains("хто ти") ? (c ? "а хто тоді ти?" : "просто гравець, чесно")
                : m.contains("як ти") || m.contains("як справи") ? (c ? "тут холодно. внизу" : "норм, а ти?")
                : m.contains("копа") ? (c ? "це не я. я тут, нагорі. зараз" : "чув? мабуть, печера")
                : m.contains("йди") || m.contains("вийди") ? (c ? "ти сам мене впустив" : "чого ти так? я ж допомогти")
                : m.contains("силует") || m.contains("бачив") ? (c ? "він питав про тебе" : "нікого не бачив. може, здалося")
                : (c ? "повтори. тільки тихіше" : "ага, зрозумів");
        AiChat.reply(p.server, e.getRawText(), c, backup);
    }

    @SubscribeEvent
    public void wake(PlayerWakeUpEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Story s = Story.get(p.server.overworld());
        if (s.joined && !s.gone && s.trustDay > 0) say("ти говорив уві сні. я відповідав", 60);
    }

    // Команди для перевірки (потрібні чити)
    @SubscribeEvent
    public void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("horror").requires(c -> c.hasPermission(2))
                .then(Commands.literal("day").then(Commands.argument("n", IntegerArgumentType.integer(1)).executes(c -> {
                    ServerLevel l = c.getSource().getServer().overworld();
                    Story s = Story.get(l);
                    s.start = l.getDayTime() / 24000 - IntegerArgumentType.getInteger(c, "n") + 1;
                    s.setDirty();
                    return 1;
                })))
                .then(Commands.literal("shadow").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    return farAway(p.serverLevel(), p) ? 1 : 0;
                }))
                .then(Commands.literal("dig").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    startDig(p.serverLevel(), p);
                    return 1;
                }))
                .then(Commands.literal("reset").executes(c -> {
                    Story s = Story.get(c.getSource().getServer().overworld());
                    s.start = -1; s.trust = s.trustDay = s.whispers = 0;
                    s.joined = s.gone = false; s.friend = null;
                    s.setDirty();
                    QUEUE.clear();
                    AiChat.clear();
                    return 1;
                })));
    }
}
