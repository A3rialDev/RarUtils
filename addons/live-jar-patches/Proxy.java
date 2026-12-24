import java.io.*;
import java.lang.classfile.*;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.constant.*;
import java.nio.file.*;

/** Routes the announcer's action bar through Quiet and makes its orange and yellow text blue. */
public class Proxy {
    public static void main(String[] args) throws Exception {
        Path file = Path.of(args[0]);
        ClassFile cf = ClassFile.of();
        ClassDesc quiet = ClassDesc.of("net.rarsmp.rareventsproxy.Quiet");
        ClassDesc player = ClassDesc.of("com.velocitypowered.api.proxy.Player");
        ClassDesc component = ClassDesc.of("net.kyori.adventure.text.Component");
        int[] bars = {0}, texts = {0};
        byte[] out = cf.transformClass(cf.parse(Files.readAllBytes(file)), ClassTransform.transformingMethodBodies((c, el) -> {
            if (el instanceof InvokeInstruction i && i.name().equalsString("sendActionBar")) {
                bars[0]++;
                c.invokestatic(quiet, "bar", MethodTypeDesc.of(ConstantDescs.CD_void, player, component));
            } else c.with(el);
        }));
        var data = new DataInputStream(new ByteArrayInputStream(out));
        var bytes = new ByteArrayOutputStream();
        var w = new DataOutputStream(bytes);
        w.writeInt(data.readInt());
        w.writeInt(data.readInt());
        int size = data.readUnsignedShort();
        w.writeShort(size);
        for (int i = 1; i < size; i++) {
            int tag = data.readUnsignedByte();
            w.writeByte(tag);
            if (tag == 1) {
                String s = data.readUTF();
                String t = s.replace("&#FF9500", "&#33A7FF").replace("&#FFD700", "&#33A7FF")
                        .replace("\u00bb", "\u27a0").replace("\u25b7", "\u27a0");
                if (!t.equals(s)) texts[0]++;
                w.writeUTF(t);
            } else {
                int n = switch (tag) { case 7, 8, 16, 19, 20 -> 2; case 15 -> 3; case 5, 6 -> 8; default -> 4; };
                w.write(data.readNBytes(n));
                if (tag == 5 || tag == 6) i++;
            }
        }
        w.write(data.readAllBytes());
        Files.write(file, bytes.toByteArray());
        System.out.println("bars " + bars[0] + " texts " + texts[0]);
        if (bars[0] != 2) throw new IllegalStateException("expected 2 action bar calls");
    }
}
