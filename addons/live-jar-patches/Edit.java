import java.io.*;
import java.lang.classfile.*;
import java.lang.constant.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public class Edit {
    static final String PKG = "net/rarsmp/rarevents/";
    static final ClassFile CF = ClassFile.of();

    public static void main(String[] args) throws Exception {
        Path dir = Path.of(args[0]).resolve(PKG);
        ClassDesc menus = ClassDesc.ofInternalName(PKG + "Menus");
        ClassDesc section = ClassDesc.ofInternalName(PKG + "Menus$Section");
        ClassDesc player = ClassDesc.of("org.bukkit.entity.Player");
        ClassDesc string = ConstantDescs.CD_String;
        int[] hit = {0, 0};

        // 1. the Kits button opened the map list
        code(dir.resolve("Menus.class"), "lambda$modes$2", (mb, me) -> {
            hit[0]++;
            mb.withCode(c -> c.aload(0).aload(1).getstatic(section, "KITS", section).iconst_0()
                .invokevirtual(menus, "catalogue", MethodTypeDesc.of(ConstantDescs.CD_void, player, section, ConstantDescs.CD_int))
                .return_());
        });
        // 2. gamemode names everywhere the plugin prettifies an id
        code(dir.resolve("Plaza.class"), "pretty", (mb, me) -> {
            hit[1]++;
            mb.transformCode((CodeModel) me, new CodeTransform() {
                public void atStart(CodeBuilder c) {
                    var other = c.newLabel();
                    c.aload(0).invokestatic(ClassDesc.ofInternalName(PKG + "ModeNames"), "of", MethodTypeDesc.of(string, string))
                        .dup().ifnull(other).areturn().labelBinding(other).pop();
                }
                public void accept(CodeBuilder c, CodeElement e) { c.with(e); }
            });
        });
        if (hit[0] != 1 || hit[1] != 1) throw new IllegalStateException("methods not found " + Arrays.toString(hit));

        // 4. no "event has started, N players" chat line: drop the text and the broadcast that sends it
        int[] silenced = {0};
        byte[] em = CF.transformClass(CF.parse(Files.readAllBytes(dir.resolve("EventManager.class"))), ClassTransform.transformingMethodBodies(new CodeTransform() {
            boolean dropped;
            public void accept(CodeBuilder c, CodeElement e) {
                if (e instanceof java.lang.classfile.instruction.InvokeDynamicInstruction d
                        && d.bootstrapArgs().stream().anyMatch(a -> a.toString().contains("event has started"))) {
                    c.pop();
                    dropped = true;
                } else if (dropped && e instanceof java.lang.classfile.instruction.InvokeInstruction i && i.name().equalsString("broadcast")) {
                    c.pop();
                    dropped = false;
                    silenced[0]++;
                } else c.with(e);
            }
        }));
        if (silenced[0] != 1) throw new IllegalStateException("start message not found " + silenced[0]);
        Files.write(dir.resolve("EventManager.class"), em);

        int[] described = {0};
        code(dir.resolve("Menus.class"), "describeMode", (mb, me) -> {
            described[0]++;
            mb.transformCode((CodeModel) me, new CodeTransform() {
                public void atStart(CodeBuilder c) {
                    c.aload(1).invokestatic(ClassDesc.ofInternalName(PKG + "ModeNames"), "oldId", MethodTypeDesc.of(string, string)).astore(1);
                }
                public void accept(CodeBuilder c, CodeElement el) { c.with(el); }
            });
        });
        if (described[0] != 1) throw new IllegalStateException("describeMode");

        // 3. text constants
        Map<String, Integer> count = new TreeMap<>();
        try (var files = Files.list(dir)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".class")).toList()) {
                Files.write(f, strings(Files.readAllBytes(f), f.getFileName().toString().equals("Menus.class"), f.getFileName().toString().startsWith("LootDrops"), count));
                var errors = CF.verify(Files.readAllBytes(f));
                if (!errors.isEmpty() && (f.endsWith("Menus.class") || f.endsWith("Plaza.class")))
                    throw new IllegalStateException(f + " " + errors.get(0));
            }
        }
        // 5. countdown: short times, no map name after it; kit name in the ready message
        ClassDesc names = ClassDesc.ofInternalName(PKG + "ModeNames");
        int[] done = {0, 0, 0};
        code(dir.resolve("Txt.class"), "clock", (mb, me) -> {
            done[0]++;
            mb.withCode(c -> c.lload(0).invokestatic(names, "shortTime", MethodTypeDesc.of(string, ConstantDescs.CD_long)).areturn());
        });
        byte[] manager = CF.transformClass(CF.parse(Files.readAllBytes(dir.resolve("EventManager.class"))), (cb, ce) -> {
            if (ce instanceof MethodModel m) {
                boolean timer = m.methodName().equalsString("timer");
                cb.transformMethod(m, MethodTransform.transformingCode((c, el) -> {
                    if (el instanceof java.lang.classfile.instruction.InvokeDynamicInstruction d) {
                        if (timer && d.typeSymbol().equals(MethodTypeDesc.of(string, string))) {
                            done[1]++;
                            c.pop().ldc("");
                            return;
                        }
                        if (d.bootstrapArgs().stream().anyMatch(a -> a.toString().contains("Event ready"))) {
                            done[2]++;
                            c.invokestatic(names, "ready", MethodTypeDesc.of(string, string, string, string));
                            return;
                        }
                    }
                    c.with(el);
                }));
            } else cb.with(ce);
        });
        if (done[0] != 1 || done[1] != 1 || done[2] != 1) throw new IllegalStateException("countdown " + Arrays.toString(done));
        var bad = CF.verify(manager);
        if (!bad.isEmpty()) throw new IllegalStateException(bad.get(0).toString());
        Files.write(dir.resolve("EventManager.class"), manager);

        // 6. countdown titles: one blue, not bold, and the gamemode in "starts in"
        {
            ClassDesc mn = ClassDesc.ofInternalName(PKG + "ModeNames");
            ClassDesc evm = ClassDesc.ofInternalName(PKG + "EventManager");
            int[] n = {0, 0, 0, 0, 0};
            for (String cls : new String[] {"EventManager.class", "EventManager$3.class"}) {
                boolean isCount = cls.contains("$");
                byte[] out = CF.transformClass(CF.parse(Files.readAllBytes(dir.resolve(cls))), (cb, ce) -> {
                    if (!(ce instanceof MethodModel m)) { cb.with(ce); return; }
                    String name = m.methodName().stringValue();
                    if (!isCount && name.equals("startingIn")) {
                        n[0]++;
                        cb.withMethod(m.methodName(), m.methodType(), m.flags().flagsMask(), mb -> mb.withCode(c -> c.aload(0)
                                .getfield(evm, "kitName", string).invokestatic(mn, "startingIn", MethodTypeDesc.of(string, string)).areturn()));
                        return;
                    }
                    boolean titles = isCount ? name.equals("run") : name.equals("second");
                    boolean timer = !isCount && name.equals("timer");
                    if (!titles && !timer) { cb.with(ce); return; }
                    cb.transformMethod(m, MethodTransform.transformingCode((c, el) -> {
                        if (titles && el instanceof java.lang.classfile.instruction.ConstantInstruction k
                                && k.constantValue() instanceof String s && (s.equals("&#FF4040") || s.equals("&#FF9500"))) {
                            n[1]++;
                            c.ldc("&#33A7FF");
                            return;
                        }
                        if (el instanceof java.lang.classfile.instruction.InvokeDynamicInstruction d) {
                            String recipe = d.bootstrapArgs().isEmpty() ? "" : d.bootstrapArgs().get(0).toString();
                            MethodTypeDesc t = d.typeSymbol();
                            if (titles && isCount && t.parameterCount() == 3) {
                                n[2]++;
                                c.invokestatic(mn, "count", MethodTypeDesc.of(string, string, string, ConstantDescs.CD_int));
                                return;
                            }
                            if (titles && !isCount && recipe.contains("Event starts in")) {
                                n[3]++;
                                c.aload(0).getfield(evm, "kitName", string)
                                        .invokestatic(mn, "startsIn", MethodTypeDesc.of(string, ConstantDescs.CD_long, string, string));
                                return;
                            }
                            if (titles && !isCount && recipe.contains("&l")) {
                                n[2]++;
                                c.invokestatic(mn, "number", MethodTypeDesc.of(string, string, ConstantDescs.CD_long));
                                return;
                            }
                            if (timer && recipe.contains("Starts in")) {
                                n[4]++;
                                c.aload(0).getfield(evm, "kitName", string)
                                        .aload(0).getfield(evm, "countdownTask", ClassDesc.of("org.bukkit.scheduler.BukkitTask"))
                                        .invokestatic(mn, "bar", MethodTypeDesc.of(string, string, string, string, ConstantDescs.CD_Object));
                                return;
                            }
                        }
                        c.with(el);
                    }));
                });
                Files.write(dir.resolve(cls), out);
            }
            System.out.println("title edits " + Arrays.toString(n));
            if (n[0] != 1 || n[1] != 4 || n[2] != 2 || n[3] != 1 || n[4] != 1) throw new IllegalStateException("titles");
        }

        // 8. no teleport when an event is set up; the title and the elevator happen on the map
        {
            ClassDesc evm = ClassDesc.ofInternalName(PKG + "EventManager");
            ClassDesc rise = ClassDesc.ofInternalName(PKG + "Rise");
            ClassDesc location = ClassDesc.of("org.bukkit.Location");
            ClassDesc plugin = ClassDesc.of("org.bukkit.plugin.Plugin");
            int[] n = new int[6];
            byte[] out = CF.transformClass(CF.parse(Files.readAllBytes(dir.resolve("EventManager.class"))), (cb, ce) -> {
                if (!(ce instanceof MethodModel mm)) { cb.with(ce); return; }
                String name = mm.methodName().stringValue();
                if (!List.of("toIsland", "finishPrepare", "second", "start").contains(name)) { cb.with(ce); return; }
                cb.transformMethod(mm, MethodTransform.transformingCode((c, el) -> {
                    if (el instanceof java.lang.classfile.instruction.InvokeInstruction i) {
                        String call = i.name().stringValue();
                        if (name.equals("toIsland") && call.equals("teleport")) {
                            n[0]++;
                            c.aload(0).getfield(evm, "phase", ClassDesc.ofInternalName(PKG + "EventManager$Phase"))
                                    .invokestatic(rise, "island", MethodTypeDesc.of(ConstantDescs.CD_boolean, player, location, ConstantDescs.CD_Enum));
                            return;
                        }
                        if (name.equals("finishPrepare") && call.equals("spawnDecor")) { n[1]++; c.pop().pop(); return; }
                        if (name.equals("second") && call.equals("titleAll")) { n[2]++; c.pop().pop().pop().pop(); return; }
                        if (name.equals("start") && call.equals("makeFighter") && i.typeSymbol().parameterCount() == 3) {
                            n[3]++;
                            int given = c.allocateLocal(java.lang.classfile.TypeKind.BOOLEAN);
                            c.istore(given).dup2().invokestatic(rise, "add", MethodTypeDesc.of(ConstantDescs.CD_void, player, location)).iload(given);
                            c.with(el);
                            return;
                        }
                        if (name.equals("start") && call.equals("titleAll")) {
                            n[4]++;
                            c.pop().pop().pop().pop().aload(0).getfield(evm, "pl", ClassDesc.ofInternalName(PKG + "RarEvents"))
                                    .invokestatic(rise, "begin", MethodTypeDesc.of(ConstantDescs.CD_void, plugin));
                            return;
                        }
                        if (name.equals("start") && call.equals("actionBarAll")) { n[5]++; c.pop().pop(); return; }
                    }
                    c.with(el);
                }));
            });
            System.out.println("arrival edits " + Arrays.toString(n));
            for (int hits : n) if (hits != 1) throw new IllegalStateException("arrival " + Arrays.toString(n));
            var odd = CF.verify(out);
            if (!odd.isEmpty()) System.out.println("verify note: " + odd.get(0));
            Files.write(dir.resolve("EventManager.class"), out);
        }

        // 9. waiting players stay in the lobby; no ticks on the last five seconds before the map
        {
            ClassDesc evm = ClassDesc.ofInternalName(PKG + "EventManager");
            ClassDesc rise = ClassDesc.ofInternalName(PKG + "Rise");
            ClassDesc phase = ClassDesc.ofInternalName(PKG + "EventManager$Phase");
            ClassDesc main = ClassDesc.ofInternalName(PKG + "RarEvents");
            ClassDesc location = ClassDesc.of("org.bukkit.Location");
            ClassDesc sound = ClassDesc.of("org.bukkit.Sound");
            int[] n = new int[3];
            byte[] out = CF.transformClass(CF.parse(Files.readAllBytes(dir.resolve("EventManager.class"))), (cb, ce) -> {
                if (!(ce instanceof MethodModel mm)) { cb.with(ce); return; }
                String name = mm.methodName().stringValue();
                if (!List.of("currentIsland", "second", "announceStart", "start").contains(name)) { cb.with(ce); return; }
                cb.transformMethod(mm, MethodTransform.transformingCode(new CodeTransform() {
                    public void atStart(CodeBuilder c) {
                        if (!name.equals("currentIsland")) return;
                        n[0]++;
                        var rest = c.newLabel();
                        c.aload(0).getfield(evm, "phase", phase).getstatic(phase, "SCHEDULED", phase).if_acmpne(rest)
                                .aload(0).getfield(evm, "pl", main).invokevirtual(main, "lobby", MethodTypeDesc.of(location)).areturn()
                                .labelBinding(rest);
                    }
                    public void accept(CodeBuilder c, CodeElement el) {
                        if (el instanceof java.lang.classfile.instruction.InvokeInstruction i && i.name().equalsString("soundAll")) {
                            if (name.equals("start")) { c.pop().pop().pop().pop(); System.out.println("start roar moved"); return; }
                            if (name.equals("second")) { n[1]++; c.pop().pop().pop().pop(); return; }
                            if (name.equals("announceStart")) {
                                n[2]++;
                                c.aload(0).invokevirtual(evm, "remaining", MethodTypeDesc.of(ConstantDescs.CD_long))
                                        .invokestatic(rise, "ping", MethodTypeDesc.of(ConstantDescs.CD_void, evm, sound,
                                                ConstantDescs.CD_float, ConstantDescs.CD_float, ConstantDescs.CD_long));
                                return;
                            }
                        }
                        c.with(el);
                    }
                }));
            });
            System.out.println("lobby edits " + Arrays.toString(n));
            if (n[0] != 1 || n[1] != 1 || n[2] < 1) throw new IllegalStateException("lobby " + Arrays.toString(n));
            Files.write(dir.resolve("EventManager.class"), out);
        }

        // 7. Events is blue: no orange, arrows instead of triangles
        int[] recoloured = {0};
        try (var files = Files.list(dir)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".class")).toList()) {
                String file = f.getFileName().toString();
                boolean keepLime = file.startsWith("LootDrops") || file.startsWith("ModeNames") || file.startsWith("Rise");
                Files.write(f, blue(Files.readAllBytes(f), keepLime, recoloured));
            }
        }
        System.out.println("recoloured " + recoloured[0]);
        System.out.println(count);
    }

    static byte[] blue(byte[] in, boolean keepLime, int[] changed) throws IOException {
        var data = new DataInputStream(new ByteArrayInputStream(in));
        var bytes = new ByteArrayOutputStream();
        var out = new DataOutputStream(bytes);
        out.writeInt(data.readInt());
        out.writeInt(data.readInt());
        int size = data.readUnsignedShort();
        out.writeShort(size);
        for (int i = 1; i < size; i++) {
            int tag = data.readUnsignedByte();
            out.writeByte(tag);
            if (tag == 1) {
                String s = data.readUTF();
                String t = s.replace("&#888888\u25b7", "&8\u27a0").replace("\u25b7", "\u27a0").replace("\u25b6", "\u27a0")
                        .replace("&#FF9500", "&#33A7FF").replace("&#FFB020", "&#33A7FF");
                if (t.contains("Event ready") || t.contains("Starting in") || t.contains("starts in") || t.contains("(kit: "))
                    t = t.replace("&#9BFF00", "&#33A7FF");
                if (!keepLime && !t.toLowerCase().contains("lootdrop"))
                    t = t.replace("&#9BFF00", "&#33A7FF").replace("&#FFFF55", "&#33A7FF").replace("&#FFFF00", "&#33A7FF");
                if (!t.equals(s)) changed[0]++;
                out.writeUTF(t);
            } else {
                int n = switch (tag) { case 7, 8, 16, 19, 20 -> 2; case 15 -> 3; case 5, 6 -> 8; default -> 4; };
                out.write(data.readNBytes(n));
                if (tag == 5 || tag == 6) i++;
            }
        }
        out.write(data.readAllBytes());
        return bytes.toByteArray();
    }

    interface Body { void rewrite(ClassBuilder mb0, MethodElement me); }
    interface MethodBody { void rewrite(MethodBuilder mb, MethodElement code); }

    static void code(Path file, String name, MethodBody body) throws IOException {
        byte[] out = CF.transformClass(CF.parse(Files.readAllBytes(file)), (cb, ce) -> {
            if (ce instanceof MethodModel m && m.methodName().equalsString(name)) {
                cb.transformMethod(m, (mb, me) -> {
                    if (me instanceof CodeModel) body.rewrite(mb, me);
                    else mb.with(me);
                });
            } else cb.with(ce);
        });
        Files.write(file, out);
    }

    /** Rewrites UTF8 constant pool entries in place; no index changes, so nothing else moves. */
    static byte[] strings(byte[] in, boolean menus, boolean loot, Map<String, Integer> count) throws IOException {
        var data = new DataInputStream(new ByteArrayInputStream(in));
        var bytes = new ByteArrayOutputStream();
        var out = new DataOutputStream(bytes);
        out.writeInt(data.readInt());
        out.writeInt(data.readInt());
        int size = data.readUnsignedShort();
        out.writeShort(size);
        for (int i = 1; i < size; i++) {
            int tag = data.readUnsignedByte();
            out.writeByte(tag);
            if (tag == 1) {
                String s = data.readUTF(), t = s.replace("\u00bb", "\u27a0")
                        .replace("&#FF9500&lEvent Started", "&#FF4040Fight")
                        .replace("&#FF9500&lAnnouncement", "&#33A7FFAnnouncement")
                        .replace("&#FF9500&lANNOUNCEMENT", "&#33A7FFANNOUNCEMENT");
                if (loot || t.toLowerCase().contains("supply drop")) t = t.replace("&#FF9500&l", "&#9BFF00").replace("&#FF9500", "&#9BFF00");
                if (s.equals(" &8\u2503 &fSort your kit")) t = "";
                if (menus) t = switch (t) {
                    case "Sword Only" -> "SwordPVP";
                    case "Mace" -> "MacePVP";
                    case "Axe" -> "AxePVP";
                    case "UHC" -> "UhcPVP";
                    default -> t;
                };
                t = t.replace("Supply Drop", "Lootdrop").replace("Supply drop", "Lootdrop").replace("supply drop", "lootdrop");
                if (!t.equals(s)) count.merge(t.length() > 14 ? "arrow text" : "'" + t + "'", 1, Integer::sum);
                out.writeUTF(t);
            } else {
                int n = switch (tag) { case 7, 8, 16, 19, 20 -> 2; case 15 -> 3; case 5, 6 -> 8; default -> 4; };
                out.write(data.readNBytes(n));
                if (tag == 5 || tag == 6) i++;
            }
        }
        out.write(data.readAllBytes());
        return bytes.toByteArray();
    }
}
