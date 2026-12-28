/*
 * Made by xPaiiN <3
 * github.com/xPaiiN/mst2-carplay-vc
 * v3.0
 * Applies two checked call-site changes without recompiling the stock class.
 */
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import java.io.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import jdk.internal.org.objectweb.asm.util.*;

public final class PatchPopupStack {
    private static final String OWNER = "de/vw/mib/desktop/internal/popup/PopupStackManagerImpl";
    private static final String POLICY = "de/vw/mib/desktop/internal/popup/ParkingPopupPolicy";
    private static String text(MethodNode m) {
        Textifier t = new Textifier();
        m.accept(new TraceMethodVisitor(t));
        StringWriter s = new StringWriter();
        t.print(new PrintWriter(s));
        return s.toString();
    }
    private static AbstractInsnNode previous(AbstractInsnNode n) {
        n = n.getPrevious();
        while (n != null && n.getOpcode() < 0) n = n.getPrevious();
        return n;
    }
    private static ClassNode read(byte[] bytes) {
        ClassNode c = new ClassNode(Opcodes.ASM5);
        new ClassReader(bytes).accept(c, ClassReader.SKIP_FRAMES);
        return c;
    }
    public static void main(String[] args) throws Exception {
        byte[] bytes;
        try (JarFile jar = new JarFile(args[0])) {
            try (InputStream in = jar.getInputStream(jar.getJarEntry(OWNER + ".class"))) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] b = new byte[8192]; int n;
                while ((n = in.read(b)) >= 0) out.write(b, 0, n);
                bytes = out.toByteArray();
            }
        }
        ClassNode old = read(bytes);
        ClassNode changed = read(bytes);
        if (!OWNER.equals(changed.name) || changed.version > 52) throw new IllegalStateException("unexpected class/major");
        for (MethodNode m : changed.methods) {
            for (AbstractInsnNode n = m.instructions.getFirst(); n != null; n = n.getNext()) {
                if (n instanceof InvokeDynamicInsnNode || (n instanceof LdcInsnNode
                    && (((LdcInsnNode)n).cst instanceof Type || ((LdcInsnNode)n).cst instanceof Handle)))
                    throw new IllegalStateException("post-Foundation opcode/constant");
            }
        }
        changed.version = 48;
        int background = 0, restriction = 0;
        for (MethodNode m : changed.methods) {
            for (AbstractInsnNode n = m.instructions.getFirst(); n != null; ) {
                AbstractInsnNode next = n.getNext();
                if (n instanceof MethodInsnNode) {
                    MethodInsnNode call = (MethodInsnNode)n;
                    if (m.name.equals("getPopupViewHandlers") && m.desc.equals("(Lde/vw/mib/desktop/internal/viewhandler/SmartViewHandler;)Ljava/util/ArrayList;")
                        && call.owner.equals("de/vw/mib/viewmanager/internal/popup/PopupInformationTable")
                        && call.name.equals("hasInvisibleInactiveArea") && call.desc.equals("(I)Z")) {
                        AbstractInsnNode p = previous(call);
                        if (!(p instanceof MethodInsnNode) || !((MethodInsnNode)p).name.equals("getPopupInfoId"))
                            throw new IllegalStateException("popup id call shape");
                        AbstractInsnNode load = previous(p);
                        if (!(load instanceof VarInsnNode) || load.getOpcode() != Opcodes.ALOAD || ((VarInsnNode)load).var != 4)
                            throw new IllegalStateException("popup entry local shape");
                        m.instructions.insertBefore(call, new VarInsnNode(Opcodes.ALOAD, 4));
                        m.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, POLICY,
                            "hasInvisibleInactiveArea", "(Lde/vw/mib/viewmanager/internal/popup/PopupInformationTable;ILde/vw/mib/desktop/internal/popup/PopupEntry;)Z", false));
                        background++;
                    } else if (m.name.equals("updatePopupInfo") && m.desc.equals("()V")
                        && call.owner.equals("de/vw/mib/widgets/models/PopupViewModel")
                        && call.name.equals("get_restrictionMode") && call.desc.equals("()I")) {
                        m.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, POLICY,
                            "getRestrictionMode", "(Lde/vw/mib/widgets/models/PopupViewModel;)I", false));
                        restriction++;
                    }
                }
                n = next;
            }
        }
        if (background != 1 || restriction != 1) throw new IllegalStateException("call counts " + background + "/" + restriction);
        ClassWriter writer = new ClassWriter(new ClassReader(bytes), ClassWriter.COMPUTE_MAXS);
        changed.accept(writer);
        byte[] result = writer.toByteArray();
        ClassNode finalClass = read(result);
        if (old.methods.size() != finalClass.methods.size() || old.fields.size() != finalClass.fields.size()
            || !old.superName.equals(finalClass.superName) || old.access != finalClass.access
            || !old.interfaces.equals(finalClass.interfaces)) throw new IllegalStateException("class ABI changed");
        for (int i = 0; i < old.fields.size(); i++) {
            FieldNode a = old.fields.get(i), b = finalClass.fields.get(i);
            if (!a.name.equals(b.name) || !a.desc.equals(b.desc) || a.access != b.access)
                throw new IllegalStateException("field ABI changed: " + a.name);
        }
        int neutral = 0, delta = 0;
        for (int i = 0; i < old.methods.size(); i++) {
            MethodNode a = old.methods.get(i), b = finalClass.methods.get(i);
            if (!a.name.equals(b.name) || !a.desc.equals(b.desc) || a.access != b.access)
                throw new IllegalStateException("method ABI changed");
            boolean differs = !text(a).equals(text(b));
            boolean permitted = a.name.equals("getPopupViewHandlers") || a.name.equals("updatePopupInfo");
            if (differs && !permitted) throw new IllegalStateException("unintended method delta: " + a.name);
            if (differs) delta++; else neutral++;
        }
        if (delta != 2) throw new IllegalStateException("missing method deltas");
        Path output = Paths.get(args[1]).resolve(OWNER + ".class");
        Files.createDirectories(output.getParent());
        Files.write(output, result);
        System.out.println("PATCH background=1 restriction=1 input-major=" + old.version + " runtime-major=" + finalClass.version);
        System.out.println("VERIFY unchanged-methods=" + neutral + " changed-methods=" + delta + " class-ABI=unchanged");
    }
}
