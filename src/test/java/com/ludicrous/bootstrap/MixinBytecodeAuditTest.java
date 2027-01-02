package com.ludicrous.bootstrap;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Full ASM bytecode audit of every compiled Ludicrous mixin against the active Minecraft version's
 * compiled classes (runs automatically on both Minecraft 26.2 and 26.3 during {@code ./gradlew test}).
 *
 * <p>Catches SpongeMixin {@code InvalidInjectionException} crashes at build time, including:
 * <ul>
 *   <li>{@code CallbackInfo} vs {@code CallbackInfoReturnable} return-type mismatches (e.g. non-void target methods)</li>
 *   <li>Target method missing, static-vs-instance mismatches, or parameter count/type mismatches on {@code @Inject}</li>
 *   <li>Missing {@code @At(value = "INVOKE" / "FIELD", target = "...")} instructions in target method bytecode</li>
 *   <li>Missing {@code @Shadow} fields/methods or {@code @Overwrite} methods</li>
 *   <li>{@code @Redirect} return-type or static-vs-instance mismatches</li>
 * </ul>
 */
class MixinBytecodeAuditTest {
    private static final String DESC_MIXIN = "Lorg/spongepowered/asm/mixin/Mixin;";
    private static final String DESC_PSEUDO = "Lorg/spongepowered/asm/mixin/Pseudo;";
    private static final String DESC_INJECT = "Lorg/spongepowered/asm/mixin/injection/Inject;";
    private static final String DESC_REDIRECT = "Lorg/spongepowered/asm/mixin/injection/Redirect;";
    private static final String DESC_OVERWRITE = "Lorg/spongepowered/asm/mixin/Overwrite;";
    private static final String DESC_SHADOW = "Lorg/spongepowered/asm/mixin/Shadow;";
    private static final String DESC_COERCE = "Lorg/spongepowered/asm/mixin/injection/Coerce;";
    private static final String DESC_CI = "Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;";
    private static final String DESC_CIR = "Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable;";

    @Test
    void everyCompiledMixinMatchesTargetMinecraftBytecodeExactly() throws Exception {
        URL location = LudicrousBootstrap.class.getProtectionDomain().getCodeSource().getLocation();
        Path classesRoot = Path.of(location.toURI());
        Path mixinRoot = classesRoot.resolve("com/ludicrous/mixin");
        assertTrue(Files.isDirectory(mixinRoot), "Expected compiled mixin classes under " + mixinRoot);

        List<Path> mixinFiles;
        try (var stream = Files.walk(mixinRoot)) {
            mixinFiles = stream
                .filter(p -> p.getFileName().toString().endsWith(".class"))
                .sorted()
                .toList();
        }
        assertFalse(mixinFiles.isEmpty(), "Expected compiled mixin classes");

        List<String> failures = new ArrayList<>();
        int verifiedMixins = 0;

        for (Path classFile : mixinFiles) {
            ClassNode mixinNode = readClass(Files.readAllBytes(classFile));
            AnnotationNode mixinAnn = findAnnotation(mixinNode, DESC_MIXIN);
            if (mixinAnn == null) {
                continue;
            }
            if (findAnnotation(mixinNode, DESC_PSEUDO) != null) {
                // Soft-dependency external mod mixin (e.g. Iris) — validated separately via unit tests
                continue;
            }

            List<String> targets = extractTargets(mixinAnn);
            if (targets.isEmpty()) {
                failures.add(mixinNode.name + ": @Mixin has no targets");
                continue;
            }

            for (String targetInternalName : targets) {
                ClassNode targetNode = loadClassFromClasspath(targetInternalName);
                if (targetNode == null) {
                    failures.add(mixinNode.name + ": target class not found on classpath: " + targetInternalName);
                    continue;
                }
                verifiedMixins++;
                auditMixinAgainstTarget(mixinNode, targetNode, failures);
            }
        }

        assertTrue(verifiedMixins >= 50, "Expected at least 50 verified mixins, got " + verifiedMixins);
        assertTrue(
            failures.isEmpty(),
            "Mixin bytecode audit failed with " + failures.size() + " error(s):\n  - " + String.join("\n  - ", failures)
        );
    }

    private static void auditMixinAgainstTarget(ClassNode mixinNode, ClassNode targetNode, List<String> failures) {
        if (mixinNode.fields != null) {
            for (FieldNode f : mixinNode.fields) {
                if (findAnnotation(f.visibleAnnotations, DESC_SHADOW) != null
                    || findAnnotation(f.invisibleAnnotations, DESC_SHADOW) != null) {
                    if (!hasFieldInHierarchy(targetNode, f.name, f.desc)) {
                        failures.add(mixinNode.name + ": @Shadow field " + f.name + ":" + f.desc
                            + " not found in " + targetNode.name);
                    }
                }
            }
        }

        if (mixinNode.methods == null) {
            return;
        }

        for (MethodNode m : mixinNode.methods) {
            if (findAnnotation(m.visibleAnnotations, DESC_SHADOW) != null
                || findAnnotation(m.invisibleAnnotations, DESC_SHADOW) != null) {
                if (!hasMethodInHierarchy(targetNode, m.name, m.desc)) {
                    failures.add(mixinNode.name + ": @Shadow method " + m.name + m.desc
                        + " not found in " + targetNode.name);
                }
            }

            if (findAnnotation(m.visibleAnnotations, DESC_OVERWRITE) != null
                || findAnnotation(m.invisibleAnnotations, DESC_OVERWRITE) != null) {
                if (findDeclaredMethod(targetNode, m.name, m.desc) == null) {
                    failures.add(mixinNode.name + ": @Overwrite method " + m.name + m.desc
                        + " not declared in " + targetNode.name);
                }
            }

            AnnotationNode injectAnn = findAnnotation(m.visibleAnnotations, DESC_INJECT);
            if (injectAnn == null) {
                injectAnn = findAnnotation(m.invisibleAnnotations, DESC_INJECT);
            }
            if (injectAnn != null) {
                auditInject(mixinNode, targetNode, m, injectAnn, failures);
            }

            AnnotationNode redirectAnn = findAnnotation(m.visibleAnnotations, DESC_REDIRECT);
            if (redirectAnn == null) {
                redirectAnn = findAnnotation(m.invisibleAnnotations, DESC_REDIRECT);
            }
            if (redirectAnn != null) {
                auditRedirect(mixinNode, targetNode, m, redirectAnn, failures);
            }
        }
    }

    private static void auditInject(
        ClassNode mixinNode,
        ClassNode targetNode,
        MethodNode handler,
        AnnotationNode injectAnn,
        List<String> failures
    ) {
        List<String> methodRefs = getStringList(injectAnn, "method");
        if (methodRefs.isEmpty()) {
            failures.add(mixinNode.name + "#" + handler.name + ": @Inject missing method attribute");
            return;
        }

        Type[] handlerArgs = Type.getArgumentTypes(handler.desc);
        boolean handlerStatic = (handler.access & Opcodes.ACC_STATIC) != 0;
        boolean usesCi = false;
        boolean usesCir = false;
        int cbIndex = -1;
        for (int i = 0; i < handlerArgs.length; i++) {
            String d = handlerArgs[i].getDescriptor();
            if (DESC_CI.equals(d)) {
                usesCi = true;
                cbIndex = i;
                break;
            }
            if (DESC_CIR.equals(d)) {
                usesCir = true;
                cbIndex = i;
                break;
            }
        }
        if (cbIndex < 0) {
            failures.add(mixinNode.name + "#" + handler.name + ": @Inject handler missing CallbackInfo/CallbackInfoReturnable");
            return;
        }

        List<AnnotationNode> ats = getAnnotationList(injectAnn, "at");
        for (String methodRef : methodRefs) {
            List<MethodNode> matches = resolveTargetMethods(targetNode, methodRef);
            if (matches.isEmpty()) {
                failures.add(mixinNode.name + "#" + handler.name + ": @Inject target method '" + methodRef
                    + "' not found in " + targetNode.name);
                continue;
            }

            for (MethodNode targetMethod : matches) {
                boolean targetStatic = (targetMethod.access & Opcodes.ACC_STATIC) != 0;
                if (targetStatic && !handlerStatic) {
                    failures.add(mixinNode.name + "#" + handler.name + ": non-static @Inject targeting static method "
                        + targetNode.name + "#" + targetMethod.name + targetMethod.desc);
                }

                Type retType = Type.getReturnType(targetMethod.desc);
                boolean targetIsVoid = retType.getSort() == Type.VOID;

                if (targetIsVoid && usesCir) {
                    failures.add(mixinNode.name + "#" + handler.name + ": uses CallbackInfoReturnable on void target "
                        + targetNode.name + "#" + targetMethod.name + targetMethod.desc);
                }
                if (!targetIsVoid && usesCi) {
                    failures.add(mixinNode.name + "#" + handler.name + ": uses CallbackInfo on non-void target "
                        + targetNode.name + "#" + targetMethod.name + targetMethod.desc
                        + " (CallbackInfoReturnable is REQUIRED!)");
                }

                Type[] targetArgs = Type.getArgumentTypes(targetMethod.desc);
                if (cbIndex > 0) {
                    if (cbIndex != targetArgs.length) {
                        failures.add(mixinNode.name + "#" + handler.name + ": declares " + cbIndex
                            + " param(s) before CallbackInfo*, but target " + targetNode.name + "#"
                            + targetMethod.name + targetMethod.desc + " has " + targetArgs.length);
                    } else {
                        for (int i = 0; i < targetArgs.length; i++) {
                            if (!handlerArgs[i].equals(targetArgs[i]) && !hasParameterAnnotation(handler, i, DESC_COERCE)) {
                                failures.add(mixinNode.name + "#" + handler.name + ": param #" + i + " is "
                                    + handlerArgs[i].getDescriptor() + " but target expects "
                                    + targetArgs[i].getDescriptor() + " on " + targetNode.name + "#"
                                    + targetMethod.name + targetMethod.desc);
                            }
                        }
                    }
                }

                verifyAtTargets(mixinNode, targetNode, handler, targetMethod, ats, failures);
            }
        }
    }

    private static void auditRedirect(
        ClassNode mixinNode,
        ClassNode targetNode,
        MethodNode handler,
        AnnotationNode redirectAnn,
        List<String> failures
    ) {
        List<String> methodRefs = getStringList(redirectAnn, "method");
        Object atVal = getAnnotationValue(redirectAnn, "at");
        List<AnnotationNode> ats = atVal instanceof AnnotationNode a ? List.of(a) : List.of();
        boolean handlerStatic = (handler.access & Opcodes.ACC_STATIC) != 0;
        Type handlerRet = Type.getReturnType(handler.desc);

        for (String methodRef : methodRefs) {
            List<MethodNode> matches = resolveTargetMethods(targetNode, methodRef);
            if (matches.isEmpty()) {
                failures.add(mixinNode.name + "#" + handler.name + ": @Redirect target method '" + methodRef
                    + "' not found in " + targetNode.name);
                continue;
            }
            for (MethodNode targetMethod : matches) {
                boolean targetStatic = (targetMethod.access & Opcodes.ACC_STATIC) != 0;
                if (targetStatic && !handlerStatic) {
                    failures.add(mixinNode.name + "#" + handler.name + ": non-static @Redirect targeting static method "
                        + targetNode.name + "#" + targetMethod.name + targetMethod.desc);
                }
                verifyAtTargets(mixinNode, targetNode, handler, targetMethod, ats, failures);

                // Verify @Redirect handler return type matches redirected INVOKE return type
                for (AnnotationNode at : ats) {
                    Object valObj = getAnnotationValue(at, "value");
                    Object tgtObj = getAnnotationValue(at, "target");
                    if ("INVOKE".equals(valObj) && tgtObj instanceof String tgt && tgt.contains("(")) {
                        Type invokedRet = Type.getReturnType(tgt.substring(tgt.indexOf('(')));
                        if (!invokedRet.equals(handlerRet)) {
                            failures.add(mixinNode.name + "#" + handler.name + ": @Redirect returns "
                                + handlerRet.getDescriptor() + " but redirected call returns "
                                + invokedRet.getDescriptor() + " (" + tgt + ")");
                        }
                    }
                }
            }
        }
    }

    private static boolean hasParameterAnnotation(MethodNode method, int paramIndex, String desc) {
        if (method.visibleParameterAnnotations != null
            && paramIndex < method.visibleParameterAnnotations.length
            && findAnnotation(method.visibleParameterAnnotations[paramIndex], desc) != null) {
            return true;
        }
        return method.invisibleParameterAnnotations != null
            && paramIndex < method.invisibleParameterAnnotations.length
            && findAnnotation(method.invisibleParameterAnnotations[paramIndex], desc) != null;
    }

    private static void verifyAtTargets(
        ClassNode mixinNode,
        ClassNode targetNode,
        MethodNode handler,
        MethodNode targetMethod,
        List<AnnotationNode> ats,
        List<String> failures
    ) {
        for (AnnotationNode at : ats) {
            Object valObj = getAnnotationValue(at, "value");
            Object tgtObj = getAnnotationValue(at, "target");
            if (!(valObj instanceof String atValue) || !(tgtObj instanceof String atTarget) || atTarget.isEmpty()) {
                continue;
            }
            if ("INVOKE".equals(atValue)) {
                if (!containsMethodInsn(targetMethod, atTarget)) {
                    failures.add(mixinNode.name + "#" + handler.name + ": @At(INVOKE) target '" + atTarget
                        + "' not found in " + targetNode.name + "#" + targetMethod.name + targetMethod.desc);
                }
            } else if ("FIELD".equals(atValue)) {
                if (!containsFieldInsn(targetMethod, atTarget)) {
                    failures.add(mixinNode.name + "#" + handler.name + ": @At(FIELD) target '" + atTarget
                        + "' not found in " + targetNode.name + "#" + targetMethod.name + targetMethod.desc);
                }
            }
        }
    }

    private static boolean containsMethodInsn(MethodNode targetMethod, String atTarget) {
        // Format: Lowner/Class;methodName(args)ret
        int semi = atTarget.indexOf(';');
        int paren = atTarget.indexOf('(');
        if (semi < 0 || paren < 0 || paren < semi) {
            return true;
        }
        String owner = atTarget.substring(1, semi);
        String name = atTarget.substring(semi + 1, paren);
        String desc = atTarget.substring(paren);
        for (AbstractInsnNode insn = targetMethod.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn instanceof MethodInsnNode mi) {
                if (mi.owner.equals(owner) && mi.name.equals(name) && mi.desc.equals(desc)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean containsFieldInsn(MethodNode targetMethod, String atTarget) {
        // Format: Lowner/Class;fieldName:Ldesc;
        int semi = atTarget.indexOf(';');
        int colon = atTarget.indexOf(':', semi);
        if (semi < 0 || colon < 0) {
            return true;
        }
        String owner = atTarget.substring(1, semi);
        String name = atTarget.substring(semi + 1, colon);
        String desc = atTarget.substring(colon + 1);
        for (AbstractInsnNode insn = targetMethod.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn instanceof FieldInsnNode fi) {
                if (fi.owner.equals(owner) && fi.name.equals(name) && fi.desc.equals(desc)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static List<MethodNode> resolveTargetMethods(ClassNode targetNode, String methodRef) {
        int paren = methodRef.indexOf('(');
        String name = paren >= 0 ? methodRef.substring(0, paren) : methodRef;
        String desc = paren >= 0 ? methodRef.substring(paren) : null;
        List<MethodNode> result = new ArrayList<>();
        if (targetNode.methods != null) {
            for (MethodNode m : targetNode.methods) {
                if (m.name.equals(name) && (desc == null || m.desc.equals(desc))) {
                    result.add(m);
                }
            }
        }
        return result;
    }

    private static MethodNode findDeclaredMethod(ClassNode node, String name, String desc) {
        if (node.methods == null) {
            return null;
        }
        for (MethodNode m : node.methods) {
            if (m.name.equals(name) && m.desc.equals(desc)) {
                return m;
            }
        }
        return null;
    }

    private static boolean hasFieldInHierarchy(ClassNode node, String name, String desc) {
        ClassNode cur = node;
        while (cur != null) {
            if (cur.fields != null) {
                for (FieldNode f : cur.fields) {
                    if (f.name.equals(name) && f.desc.equals(desc)) {
                        return true;
                    }
                }
            }
            cur = cur.superName != null ? loadClassFromClasspath(cur.superName) : null;
        }
        return false;
    }

    private static boolean hasMethodInHierarchy(ClassNode node, String name, String desc) {
        ClassNode cur = node;
        while (cur != null) {
            if (findDeclaredMethod(cur, name, desc) != null) {
                return true;
            }
            if (cur.interfaces != null) {
                for (String iface : cur.interfaces) {
                    ClassNode ifaceNode = loadClassFromClasspath(iface);
                    if (ifaceNode != null && hasMethodInHierarchy(ifaceNode, name, desc)) {
                        return true;
                    }
                }
            }
            cur = cur.superName != null ? loadClassFromClasspath(cur.superName) : null;
        }
        return false;
    }

    private static List<String> extractTargets(AnnotationNode mixinAnn) {
        List<String> targets = new ArrayList<>();
        Object val = getAnnotationValue(mixinAnn, "value");
        if (val instanceof List<?> list) {
            for (Object o : list) {
                if (o instanceof Type t) {
                    targets.add(t.getInternalName());
                }
            }
        }
        Object strTargets = getAnnotationValue(mixinAnn, "targets");
        if (strTargets instanceof List<?> list) {
            for (Object o : list) {
                if (o instanceof String s) {
                    targets.add(s.replace('.', '/'));
                }
            }
        }
        return targets;
    }

    private static List<String> getStringList(AnnotationNode ann, String key) {
        Object val = getAnnotationValue(ann, key);
        List<String> out = new ArrayList<>();
        if (val instanceof String s) {
            out.add(s);
        } else if (val instanceof List<?> list) {
            for (Object o : list) {
                if (o instanceof String s) {
                    out.add(s);
                }
            }
        }
        return out;
    }

    private static List<AnnotationNode> getAnnotationList(AnnotationNode ann, String key) {
        Object val = getAnnotationValue(ann, key);
        List<AnnotationNode> out = new ArrayList<>();
        if (val instanceof AnnotationNode a) {
            out.add(a);
        } else if (val instanceof List<?> list) {
            for (Object o : list) {
                if (o instanceof AnnotationNode a) {
                    out.add(a);
                }
            }
        }
        return out;
    }

    private static Object getAnnotationValue(AnnotationNode ann, String key) {
        if (ann == null || ann.values == null) {
            return null;
        }
        for (int i = 0; i + 1 < ann.values.size(); i += 2) {
            if (key.equals(ann.values.get(i))) {
                return ann.values.get(i + 1);
            }
        }
        return null;
    }

    private static AnnotationNode findAnnotation(ClassNode node, String desc) {
        AnnotationNode a = findAnnotation(node.visibleAnnotations, desc);
        return a != null ? a : findAnnotation(node.invisibleAnnotations, desc);
    }

    private static AnnotationNode findAnnotation(List<AnnotationNode> anns, String desc) {
        if (anns == null) {
            return null;
        }
        for (AnnotationNode a : anns) {
            if (desc.equals(a.desc)) {
                return a;
            }
        }
        return null;
    }

    private static ClassNode loadClassFromClasspath(String internalName) {
        try (InputStream in = MixinBytecodeAuditTest.class.getClassLoader().getResourceAsStream(internalName + ".class")) {
            if (in == null) {
                return null;
            }
            return readClass(in.readAllBytes());
        } catch (Exception e) {
            return null;
        }
    }

    private static ClassNode readClass(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        return node;
    }
}
