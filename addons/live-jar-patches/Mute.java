import java.lang.classfile.*;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.constant.ClassDesc;
import java.nio.file.*;

/** Turns every World/Player playSound call in the given classes into stack pops. */
public class Mute {
    public static void main(String[] args) throws Exception {
        ClassFile cf = ClassFile.of();
        for (String name : args) {
            Path file = Path.of(name);
            int[] removed = {0};
            byte[] out = cf.transformClass(cf.parse(Files.readAllBytes(file)), ClassTransform.transformingMethodBodies((code, element) -> {
                if (element instanceof InvokeInstruction call && call.name().equalsString("playSound")
                        && call.owner().asInternalName().startsWith("org/bukkit/")) {
                    var params = call.typeSymbol().parameterList();
                    for (int i = params.size() - 1; i >= 0; i--) {
                        String d = params.get(i).descriptorString();
                        if (d.equals("J") || d.equals("D")) code.pop2(); else code.pop();
                    }
                    code.pop();
                    removed[0]++;
                } else {
                    code.with(element);
                }
            }));
            var errors = cf.verify(out);
            if (!errors.isEmpty()) throw new IllegalStateException(name + " " + errors.get(0));
            Files.write(file, out);
            System.out.println(file.getFileName() + ": removed " + removed[0]);
        }
    }
}
