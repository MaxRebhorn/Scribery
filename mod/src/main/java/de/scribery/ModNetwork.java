package de.scribery;

import java.util.List;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Items;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import net.minecraft.network.RegistryFriendlyByteBuf;

/**
 * Nachrichten vom Client zum Server. Der Server prueft jede: Entfernung, Block und dass der Client nie mehr
 * beansprucht, als wirklich im Block liegt.
 */
public final class ModNetwork {
    private static final double REACH_SQR = 8.0 * 8.0;

    private ModNetwork() {}

    /** Ein fertig gedruckter Bogen, den der Schrank herausgeben soll. */
    public record SheetOut(int fragment, int page, List<String> lines) {
        public static final StreamCodec<ByteBuf, SheetOut> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SheetOut::fragment,
                ByteBufCodecs.VAR_INT, SheetOut::page,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(64)), SheetOut::lines,
                SheetOut::new);
    }

    /**
     * Was in der Presse verbraucht wurde: Verschleiss je Letter-Typ, Tinte, Papier, dazu die neue Setzform
     * und die neu gedruckten Boegen.
     */
    public record CommitCabinet(BlockPos pos, List<Integer> lost, int inkUsed, int paperUsed, String forme,
            List<SheetOut> sheets) implements CustomPacketPayload {
        public static final Type<CommitCabinet> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Scribery.MODID, "commit_cabinet"));
        public static final StreamCodec<ByteBuf, CommitCabinet> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, CommitCabinet::pos,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(64)), CommitCabinet::lost,
                ByteBufCodecs.VAR_INT, CommitCabinet::inkUsed,
                ByteBufCodecs.VAR_INT, CommitCabinet::paperUsed,
                ByteBufCodecs.STRING_UTF8, CommitCabinet::forme,
                SheetOut.CODEC.apply(ByteBufCodecs.list(16)), CommitCabinet::sheets,
                CommitCabinet::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Der Spieler nimmt das aufgelegte Fragment vom Pult oder den Bogen vom Uebersetzungstisch zurueck. */
    public record TakeItem(BlockPos pos) implements CustomPacketPayload {
        public static final Type<TakeItem> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Scribery.MODID, "take_item"));
        public static final StreamCodec<ByteBuf, TakeItem> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, TakeItem::pos, TakeItem::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Der Spieler will Vorraete aus seinem Inventar in den Schrank fuellen. mode 0 = Letter Types, 1 = Tinte und Papier. */
    public record Refill(BlockPos pos, int mode) implements CustomPacketPayload {
        public static final Type<Refill> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Scribery.MODID, "refill"));
        public static final StreamCodec<ByteBuf, Refill> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Refill::pos, ByteBufCodecs.VAR_INT, Refill::mode, Refill::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Die Ablage eines Tisches oder einer Presse leeren. */
    public record TakeOutput(BlockPos pos) implements CustomPacketPayload {
        public static final Type<TakeOutput> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Scribery.MODID, "take_output"));
        public static final StreamCodec<ByteBuf, TakeOutput> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, TakeOutput::pos, TakeOutput::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Server an Client: das fertige Blatt wurde nicht angenommen. */
    public record DeskRejected(BlockPos pos, String reason) implements CustomPacketPayload {
        public static final Type<DeskRejected> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Scribery.MODID, "desk_rejected"));
        public static final StreamCodec<ByteBuf, DeskRejected> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, DeskRejected::pos, ByteBufCodecs.STRING_UTF8, DeskRejected::reason, DeskRejected::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Stand des Uebersetzungstisches: Tinte, Taefelchen und, wenn fertig, die Uebersetzung (ein Wort pro Eintrag). */
    public record CommitDesk(BlockPos pos, int inkUsed, int tabletsUsed, List<String> english, List<String> lines, int page, int typed) implements CustomPacketPayload {
        public static final Type<CommitDesk> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Scribery.MODID, "spend_desk"));
        // Sieben Felder: mehr als StreamCodec.composite kann, darum von Hand
        private static final StreamCodec<ByteBuf, List<String>> STRINGS = ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(64));
        public static final StreamCodec<ByteBuf, CommitDesk> CODEC = StreamCodec.of((buf, p) -> {
            BlockPos.STREAM_CODEC.encode(buf, p.pos());
            ByteBufCodecs.VAR_INT.encode(buf, p.inkUsed());
            ByteBufCodecs.VAR_INT.encode(buf, p.tabletsUsed());
            STRINGS.encode(buf, p.english());
            STRINGS.encode(buf, p.lines());
            ByteBufCodecs.VAR_INT.encode(buf, p.page());
            ByteBufCodecs.VAR_INT.encode(buf, p.typed());
        }, buf -> new CommitDesk(BlockPos.STREAM_CODEC.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf), STRINGS.decode(buf), STRINGS.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf)));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Die angefangene Uebersetzung, damit der Tisch sie behaelt. */
    public record SaveDesk(BlockPos pos, String progress) implements CustomPacketPayload {
        public static final Type<SaveDesk> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Scribery.MODID, "save_desk"));
        public static final StreamCodec<ByteBuf, SaveDesk> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, SaveDesk::pos,
                ByteBufCodecs.STRING_UTF8, SaveDesk::progress,
                SaveDesk::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Vom Server zum Client: die ganze Sammlung des Spielers im Manuscript Archive (siehe ArchiveService). */
    public record SyncArchive(List<ArchiveData.Entry> entries, List<String> stored) implements CustomPacketPayload {
        public static final Type<SyncArchive> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Scribery.MODID, "sync_archive"));
        public static final StreamCodec<ByteBuf, SyncArchive> CODEC = StreamCodec.composite(
                ArchiveData.Entry.STREAM_CODEC.apply(ByteBufCodecs.list(4096)), SyncArchive::entries,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(65536)), SyncArchive::stored, SyncArchive::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Vom Client zum Server: dieses eingelagerte Fragment aus dem Archiv bei {@code pos} herausnehmen (Klick im Archiv-Screen). */
    public record TakeFragment(BlockPos pos, String id) implements CustomPacketPayload {
        public static final Type<TakeFragment> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Scribery.MODID, "take_fragment"));
        public static final StreamCodec<ByteBuf, TakeFragment> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, TakeFragment::pos,
                ByteBufCodecs.STRING_UTF8, TakeFragment::id, TakeFragment::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }


    /** Vom Client zum Server: diese im Archiv liegenden, aufeinanderfolgenden Fragmente zu einem Text zusammenstitchen. */
    public record StitchFragments(BlockPos pos, List<String> ids) implements CustomPacketPayload {
        public static final Type<StitchFragments> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Scribery.MODID, "stitch_fragments"));
        public static final StreamCodec<ByteBuf, StitchFragments> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, StitchFragments::pos,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(de.scribery.core.Stitch.MAX_PARTS)), StitchFragments::ids,
                StitchFragments::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    // ---- Gemeinsames Arbeiten (siehe CoopRooms) ----

    /** Client -> Server: Tisch {@code pos} betreten oder verlassen. */
    public record CoopJoin(BlockPos pos, boolean join) implements CustomPacketPayload {
        public static final Type<CoopJoin> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Scribery.MODID, "coop_join"));
        public static final StreamCodec<ByteBuf, CoopJoin> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, CoopJoin::pos, ByteBufCodecs.BOOL, CoopJoin::join, CoopJoin::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client -> Server: mein Arbeitsstand am Tisch. */
    public record CoopStateIn(BlockPos pos, int seq, String payload) implements CustomPacketPayload {
        public static final Type<CoopStateIn> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Scribery.MODID, "coop_state_in"));
        public static final StreamCodec<ByteBuf, CoopStateIn> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, CoopStateIn::pos, ByteBufCodecs.VAR_INT, CoopStateIn::seq,
                ByteBufCodecs.STRING_UTF8, CoopStateIn::payload, CoopStateIn::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client -> Server: wo mein Mauszeiger steht (Leinwand-Pixel) und was ich in der Hand halte. */
    public record CoopCursorIn(BlockPos pos, int x, int y, String hold) implements CustomPacketPayload {
        public static final Type<CoopCursorIn> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Scribery.MODID, "coop_cursor_in"));
        public static final StreamCodec<ByteBuf, CoopCursorIn> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, CoopCursorIn::pos, ByteBufCodecs.VAR_INT, CoopCursorIn::x,
                ByteBufCodecs.VAR_INT, CoopCursorIn::y, ByteBufCodecs.STRING_UTF8, CoopCursorIn::hold, CoopCursorIn::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server -> Client: wer gerade am Tisch sitzt, in der Reihenfolge des Beitritts (der erste ist der aelteste). */
    public record CoopRoster(BlockPos pos, List<String> ids, List<String> names) implements CustomPacketPayload {
        public static final Type<CoopRoster> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Scribery.MODID, "coop_roster"));
        public static final StreamCodec<ByteBuf, CoopRoster> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, CoopRoster::pos,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(16)), CoopRoster::ids,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(16)), CoopRoster::names, CoopRoster::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server -> Client: der Arbeitsstand von {@code sender}; geht auch an den Absender zurueck. */
    public record CoopState(BlockPos pos, String sender, int seq, String payload) implements CustomPacketPayload {
        public static final Type<CoopState> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Scribery.MODID, "coop_state"));
        public static final StreamCodec<ByteBuf, CoopState> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, CoopState::pos, ByteBufCodecs.STRING_UTF8, CoopState::sender,
                ByteBufCodecs.VAR_INT, CoopState::seq, ByteBufCodecs.STRING_UTF8, CoopState::payload, CoopState::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server -> Client: Mauszeiger und Hand eines anderen Spielers. */
    public record CoopCursor(BlockPos pos, String sender, int x, int y, String hold) implements CustomPacketPayload {
        public static final Type<CoopCursor> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Scribery.MODID, "coop_cursor"));
        public static final StreamCodec<ByteBuf, CoopCursor> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, CoopCursor::pos, ByteBufCodecs.STRING_UTF8, CoopCursor::sender,
                ByteBufCodecs.VAR_INT, CoopCursor::x, ByteBufCodecs.VAR_INT, CoopCursor::y,
                ByteBufCodecs.STRING_UTF8, CoopCursor::hold, CoopCursor::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }


    /** Client -> Server: ein kurzes Ereignis (Animation), das die anderen am Tisch nachspielen sollen. */
    public record CoopEventIn(BlockPos pos, String text) implements CustomPacketPayload {
        public static final Type<CoopEventIn> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Scribery.MODID, "coop_event_in"));
        public static final StreamCodec<ByteBuf, CoopEventIn> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, CoopEventIn::pos, ByteBufCodecs.STRING_UTF8, CoopEventIn::text, CoopEventIn::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server -> Client: das Ereignis eines anderen Spielers. */
    public record CoopEvent(BlockPos pos, String sender, String text) implements CustomPacketPayload {
        public static final Type<CoopEvent> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Scribery.MODID, "coop_event"));
        public static final StreamCodec<ByteBuf, CoopEvent> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, CoopEvent::pos, ByteBufCodecs.STRING_UTF8, CoopEvent::sender,
                ByteBufCodecs.STRING_UTF8, CoopEvent::text, CoopEvent::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Knopf "Ask" im Handelsfenster des Schreibers: statt der Angebote das Fragefenster oeffnen. */
    public record OpenAsk() implements CustomPacketPayload {
        public static final Type<OpenAsk> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Scribery.MODID, "open_ask"));
        public static final StreamCodec<ByteBuf, OpenAsk> CODEC = StreamCodec.unit(new OpenAsk());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Ein getipptes Wort an den Schreiber. */
    public record AskWord(int containerId, String word) implements CustomPacketPayload {
        public static final Type<AskWord> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Scribery.MODID, "ask_word"));
        public static final StreamCodec<ByteBuf, AskWord> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, AskWord::containerId, ByteBufCodecs.STRING_UTF8, AskWord::word, AskWord::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Was der Schreiber antwortet. */
    public record AskAnswer(int containerId, String text) implements CustomPacketPayload {
        public static final Type<AskAnswer> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Scribery.MODID, "ask_answer"));
        public static final StreamCodec<ByteBuf, AskAnswer> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, AskAnswer::containerId, ByteBufCodecs.STRING_UTF8, AskAnswer::text, AskAnswer::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Laengste Zustandsnachricht, die der Server weiterreicht. */
    private static final int MAX_STATE = 12000;

    /** Was der Lader zum Anmelden der Nachrichten anbietet. Die Handler laufen im Haupt-Thread (Server: mit dem Absender). */
    public interface Registrar {
        <T extends CustomPacketPayload> void toServer(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
                BiConsumer<T, ServerPlayer> handler);

        <T extends CustomPacketPayload> void toClient(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
                Consumer<T> handler);
    }

    /** Vom Lader aufgerufen: meldet alle Nachrichten des Mods an. */
    public static void register(Registrar r) {
        r.toClient(SyncArchive.TYPE, SyncArchive.CODEC, p -> de.scribery.client.ClientArchive.set(ArchiveData.fromEntries(p.entries()), p.stored()));
        r.toServer(OpenAsk.TYPE, OpenAsk.CODEC, (p, player) -> AskService.open(player));
        r.toServer(AskWord.TYPE, AskWord.CODEC, AskService::ask);
        r.toClient(AskAnswer.TYPE, AskAnswer.CODEC, p -> de.scribery.client.ScribeAskScreen.answer(p.containerId(), p.text()));
        r.toServer(TakeFragment.TYPE, TakeFragment.CODEC, ModNetwork::takeFragment);
        r.toServer(StitchFragments.TYPE, StitchFragments.CODEC, ModNetwork::stitchFragments);
        r.toServer(CommitCabinet.TYPE, CommitCabinet.CODEC, ModNetwork::commit);
        r.toServer(TakeItem.TYPE, TakeItem.CODEC, ModNetwork::take);
        r.toServer(Refill.TYPE, Refill.CODEC, ModNetwork::refill);
        r.toServer(CommitDesk.TYPE, CommitDesk.CODEC, ModNetwork::commitDesk);
        r.toServer(SaveDesk.TYPE, SaveDesk.CODEC, ModNetwork::saveDesk);
        r.toServer(TakeOutput.TYPE, TakeOutput.CODEC, ModNetwork::takeOutput);
        r.toClient(DeskRejected.TYPE, DeskRejected.CODEC, p -> de.scribery.client.ClientHooks.deskRejected(p.pos(), p.reason()));
        r.toServer(CoopJoin.TYPE, CoopJoin.CODEC, (p, player) -> CoopRooms.join(player, p.pos(), p.join()));
        r.toServer(CoopStateIn.TYPE, CoopStateIn.CODEC, (p, player) -> {
            if (p.payload().length() <= MAX_STATE) CoopRooms.state(player, p.pos(), p.seq(), p.payload());
        });
        r.toServer(CoopCursorIn.TYPE, CoopCursorIn.CODEC, (p, player) -> {
            if (p.hold().length() <= 24) CoopRooms.cursor(player, p.pos(), p.x(), p.y(), p.hold());
        });
        r.toServer(CoopEventIn.TYPE, CoopEventIn.CODEC, (p, player) -> {
            if (p.text().length() <= 600) CoopRooms.event(player, p.pos(), p.text());
        });
        r.toClient(CoopEvent.TYPE, CoopEvent.CODEC, p -> de.scribery.client.ClientCoop.onEvent(p.pos(), p.sender(), p.text()));
        r.toClient(CoopRoster.TYPE, CoopRoster.CODEC, p -> de.scribery.client.ClientCoop.onRoster(p.pos(), p.ids(), p.names()));
        r.toClient(CoopState.TYPE, CoopState.CODEC, p -> de.scribery.client.ClientCoop.onState(p.pos(), p.sender(), p.seq(), p.payload()));
        r.toClient(CoopCursor.TYPE, CoopCursor.CODEC, p -> de.scribery.client.ClientCoop.onCursor(p.pos(), p.sender(), p.x(), p.y(), p.hold()));
    }

    /** Vom Client zum Server schicken. */
    public static void sendToServer(CustomPacketPayload payload) {
        Platform.get().sendToServer(payload);
    }

    private static void saveDesk(SaveDesk p, ServerPlayer player) {
        if (player.distanceToSqr(p.pos().getCenter()) > REACH_SQR || p.progress().length() > MAX_STATE) return;
        if (player.level().getBlockEntity(p.pos()) instanceof DeskBlockEntity be) be.setProgress(p.progress());
    }

    private static void commitDesk(CommitDesk p, ServerPlayer player) {
        boolean finished = !p.english().isEmpty();
        if (player.distanceToSqr(p.pos().getCenter()) > REACH_SQR
                || !(player.level().getBlockEntity(p.pos()) instanceof DeskBlockEntity be)) {
            if (finished) reject(player, p.pos(), "The desk is out of reach");
            return;
        }
        SheetData sheet = be.sheetData();
        boolean direct = sheet == null && be.manuscriptIndex() >= 0;
        if (finished) {
            // Erst alles pruefen, dann verbrauchen: eine abgelehnte Arbeit kostet nichts
            if (direct) {
                // Aus dem Original uebersetzt: Der Bogen entsteht hier, mit den Zeilen, die der Server selbst ausrechnet.
                sheet = new SheetData(be.manuscriptIndex(), p.page(), Translation.pageLines(be.manuscriptIndex(), p.page()), List.of());
            }
            if (sheet == null || !sheet.translatable()) {
                reject(player, p.pos(), "There is no sheet on the desk anymore");
                return;
            }
            if (!Translation.isCorrect(sheet, p.english())) {
                reject(player, p.pos(), "The translation does not match the sheet");
                return;
            }
            if (be.paper() <= 0) {
                reject(player, p.pos(), "No paper on the desk");
                return;
            }
        }
        if (!be.spend(p.inkUsed(), p.tabletsUsed())) {
            com.mojang.logging.LogUtils.getLogger().warn("[scribery] Tisch {} lehnt Meldung von {} ab: verbraucht Tinte {} Taefelchen {} (Tisch hat {} und {})",
                    p.pos(), player.getGameProfile().getName(), p.inkUsed(), p.tabletsUsed(), be.ink(), be.tablets());
            reject(player, p.pos(), "Not enough ink or word tablets on the desk");
            return;
        }
        if (!finished) return;
        be.usePaper();
        if (!direct) be.setSheet(net.minecraft.world.item.ItemStack.EMPTY);
        be.putInTray(SheetItem.of(ModItems.TRANSLATED_SHEET.get(),
                new SheetData(sheet.fragment(), sheet.page(), sheet.lines(), p.english())));
        player.level().playSound(null, p.pos(), SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1f, 1f);
        int xp = ScribeXp.award(player, sheet.fragment(), sheet.page(),
                direct ? de.scribery.core.XpRules.Stage.DIRECT : de.scribery.core.XpRules.Stage.DESK, p.typed());
        if (xp > 0) player.displayClientMessage(net.minecraft.network.chat.Component.literal("+" + xp + " XP"), true);
    }

    /** Sagt dem Spieler, warum sein Blatt nicht entstanden ist; der Tisch-Bildschirm nimmt das Schreiben zurueck. */
    private static void reject(ServerPlayer player, BlockPos pos, String reason) {
        com.mojang.logging.LogUtils.getLogger().warn("[scribery] Tisch {}: Blatt von {} abgelehnt: {}",
                pos, player.getGameProfile().getName(), reason);
        player.displayClientMessage(net.minecraft.network.chat.Component.literal(reason), false);
        Platform.get().sendToPlayer(player, new DeskRejected(pos, reason));
    }

    private static void takeOutput(TakeOutput p, ServerPlayer player) {
        if (player.distanceToSqr(p.pos().getCenter()) > REACH_SQR) return;
        if (player.level().getBlockEntity(p.pos()) instanceof TrayBlockEntity be && be.giveTray(player)) {
            player.level().playSound(null, p.pos(), SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6f, 1.2f);
        }
    }

    /** Der Server gibt nur heraus, was wirklich eingelagert ist, und nimmt es dabei aus der Liste (kein Verdoppeln). */
    private static void stitchFragments(StitchFragments p, ServerPlayer player) {
        if (player.distanceToSqr(p.pos().getCenter()) > REACH_SQR) return;
        ArchiveBlockEntity archive = ArchiveBlock.archiveFor(player, p.pos());
        if (archive == null) return;
        var out = ArchiveService.stitch(archive, p.ids());
        if (out == null) {
            ArchiveService.message(player, "Only neighbouring texts that lie in this archive can be stitched.");
            return;
        }
        ArchiveService.sync(player, archive);
        if (!player.getInventory().add(out)) player.drop(out, false);
        player.level().playSound(null, p.pos(), SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1f, 1.2f);
    }

    private static void takeFragment(TakeFragment p, ServerPlayer player) {
        if (player.distanceToSqr(p.pos().getCenter()) > REACH_SQR) return;
        ArchiveBlockEntity archive = ArchiveBlock.archiveFor(player, p.pos());
        if (archive == null) return;
        var out = ArchiveService.takeOut(archive, p.id());
        if (out == null) return;
        ArchiveService.sync(player, archive);
        if (!player.getInventory().add(out)) player.drop(out, false);
        player.level().playSound(null, p.pos(), SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1f, 0.8f);
    }

    private static void take(TakeItem p, ServerPlayer player) {
        if (player.distanceToSqr(p.pos().getCenter()) > REACH_SQR) return;
        var be = player.level().getBlockEntity(p.pos());
        net.minecraft.world.item.ItemStack back = net.minecraft.world.item.ItemStack.EMPTY;
        if (be instanceof LecternBlockEntity l) {
            back = l.fragment();
            l.setFragment(net.minecraft.world.item.ItemStack.EMPTY);
        } else if (be instanceof DeskBlockEntity d) {
            back = d.sheet();
            d.setSheet(net.minecraft.world.item.ItemStack.EMPTY);
            if (back.isEmpty()) {
                back = d.manuscript();
                d.setManuscript(net.minecraft.world.item.ItemStack.EMPTY);
            }
        }
        if (back.isEmpty()) return;
        if (!player.getInventory().add(back)) player.drop(back, false);
        player.level().playSound(null, p.pos(), SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 1f, 1f);
    }

    private static void refill(Refill p, ServerPlayer player) {
        if (player.distanceToSqr(p.pos().getCenter()) > REACH_SQR) return;
        if (!(player.level().getBlockEntity(p.pos()) instanceof CabinetBlockEntity be)) return;
        var inv = player.getInventory();
        for (int i = 0; i < inv.items.size(); i++) {
            var stack = inv.items.get(i);
            if (stack.isEmpty()) continue;
            if (p.mode() == 0) {
                int letter = ModItems.letterIndex(stack.getItem());
                if (letter < 0) continue;
                be.addLetters(letter, stack.getCount());
            } else if (Ink.value(stack) > 0) {
                be.addInk(stack.getCount() * Ink.value(stack));
                var rest = Ink.leftover(stack, stack.getCount());
                if (!rest.isEmpty()) {
                    inv.items.set(i, rest);
                    continue;
                }
            } else if (stack.is(Items.PAPER)) {
                be.addPaper(stack.getCount());
            } else {
                continue;
            }
            inv.items.set(i, net.minecraft.world.item.ItemStack.EMPTY);
        }
        player.level().playSound(null, p.pos(), SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6f, 1.2f);
    }

    private static void commit(CommitCabinet p, ServerPlayer player) {
        if (player.distanceToSqr(p.pos().getCenter()) > REACH_SQR) return;
        if (!(player.level().getBlockEntity(p.pos()) instanceof CabinetBlockEntity be)) return;
        int taken = be.commit(p.lost().stream().mapToInt(Integer::intValue).toArray(), p.inkUsed(), p.paperUsed(), p.forme());
        if (taken < 0) {
            com.mojang.logging.LogUtils.getLogger().warn("Letter cabinet at {} rejected a press report from {}", p.pos(), player.getName().getString());
            return;
        }
        // Jeder Bogen kostet ein Blatt Papier: nie mehr Boegen, als Papier verbraucht wurde.
        int allowed = taken;
        for (SheetOut s : p.sheets()) {
            if (allowed-- <= 0) break;
            if (s.lines().size() > 16 || s.lines().stream().anyMatch(l -> l.length() > 64)) continue;
            var printed = new SheetData(s.fragment(), s.page(), s.lines(), List.of());
            // Freier Druck (Fragment -1) darf alles sein: er laesst sich weder uebersetzen noch ablegen.
            if (s.fragment() != -1 && !Translation.matchesPage(printed)) {
                com.mojang.logging.LogUtils.getLogger().warn("[scribery] Bogen von {} passt nicht zum Manuskript {} Seite {}",
                        player.getGameProfile().getName(), s.fragment(), s.page());
                continue;
            }
            if (s.fragment() != -1) ScribeXp.award(player, s.fragment(), s.page(), de.scribery.core.XpRules.Stage.PRESS, 0);
            var stack = SheetItem.of(ModItems.PRINTED_SHEET.get(), printed);
            // Der Bogen bleibt auf der Presse liegen, bis ihn jemand nimmt
            var pressPos = PressBlockEntity.find(player.level(), p.pos());
            if (pressPos != null && player.level().getBlockEntity(pressPos) instanceof PressBlockEntity press) press.putInTray(stack);
            else if (!player.getInventory().add(stack)) player.drop(stack, false);
        }
    }
}
