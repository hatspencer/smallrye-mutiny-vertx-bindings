package io.smallrye.mutiny.vertx.apigenerator.utils;

import java.util.List;
import java.util.Optional;

import com.github.javaparser.resolution.types.ResolvedType;
import com.palantir.javapoet.CodeBlock;
import com.palantir.javapoet.TypeName;

import io.smallrye.mutiny.vertx.TypeArg;
import io.smallrye.mutiny.vertx.apigenerator.analysis.ShimClass;
import io.smallrye.mutiny.vertx.apigenerator.analysis.ShimField;
import io.smallrye.mutiny.vertx.apigenerator.collection.VertxGenMethod;
import io.smallrye.mutiny.vertx.apigenerator.shims.DelegateShimModule;
import io.smallrye.mutiny.vertx.apigenerator.types.JavaType;
import io.smallrye.mutiny.vertx.apigenerator.types.TypeDescriber;

/**
 * Builds the {@link TypeArg} expression for a type. The {@code TypeArg} wraps a bare object into its shim, and
 * unwraps the shim.
 * The first rule that applies gives the result:
 * <ol>
 * <li>Type variable of the method: the {@code __typeArg_n} field of the first parameter that has this variable as
 * type argument {@code n}. The parameter type must be a concrete Vert.x Gen type. If there is no such parameter, or
 * if a {@code @Nullable} parameter is null at run time, the result is {@link TypeArg#unknown()}.</li>
 * <li>Type variable of the shim class: the {@code __typeArg_n} field of the shim for the variable with the same
 * name.</li>
 * <li>Vert.x Gen type: a {@code TypeArg} that calls {@code newInstance}. These rules also give the type args of its
 * type arguments.</li>
 * <li>All other types: {@link TypeArg#unknown()}, which does no conversion.</li>
 * </ol>
 * The {@code method} is {@code null} when there is no method, for example for a constant. Then only rules 3 and 4
 * apply.
 */
public interface TypeArgHelper {

    static CodeBlock typeArgFor(ShimClass shim, VertxGenMethod method, ResolvedType type) {
        return typeArgFor(shim, method, type, 0);
    }

    /**
     * @return the {@code newInstance} call that makes the shim of {@code expression}, a bare object of the Vert.x Gen
     *         {@code type}. The call has type args only if the type has type arguments.
     */
    static CodeBlock newInstance(ShimClass shim, VertxGenMethod method, ResolvedType type, String expression) {
        return newInstance(shim, method, type, expression, 0);
    }

    static boolean needsConversion(ShimClass shim, VertxGenMethod method, ResolvedType type) {
        return shim.isVertxGen(type) || heldTypeArg(shim, method, type).isPresent();
    }

    /**
     * @return the {@code __typeArg_n} expression for the type variable (rules 1 and 2), or empty if there is none
     */
    static Optional<CodeBlock> heldTypeArg(ShimClass shim, VertxGenMethod method, ResolvedType type) {
        if (method == null || !type.isTypeVariable()) {
            return Optional.empty();
        }

        String name = type.asTypeParameter().getName();
        if (method.getTypeParameters().stream().anyMatch(parameter -> parameter.getName().equals(name))) {
            return carriedTypeArg(shim, method, name);
        }

        String typeArgType = TypeArg.class.getName() + "<" + name + ">";
        return shim.getFields().stream()
                .filter(field -> field.getType().asString().equals(typeArgType))
                .map(ShimField::getName)
                .map(field -> CodeBlock.of("$L", field))
                .findFirst();
    }

    private static Optional<CodeBlock> carriedTypeArg(ShimClass shim, VertxGenMethod method, String name) {
        for (VertxGenMethod.ResolvedParameter parameter : method.getParameters()) {
            ResolvedType type = parameter.type();
            if (!shim.isVertxGen(type) || !shim.getVertxGen(type).concrete() || !TypeUtils.isParameterizedType(type)) {
                continue;
            }
            List<ResolvedType> arguments = TypeUtils.getTypeParameters(type);
            for (int i = 0; i < arguments.size(); i++) {
                ResolvedType argument = arguments.get(i);
                if (argument.isTypeVariable() && argument.asTypeParameter().getName().equals(name)) {
                    String field = DelegateShimModule.TypeVarField.nameOf(i);
                    if (parameter.nullable()) {
                        return Optional.of(CodeBlock.of("($L == null ? $T.<$L>unknown() : $L.$L)",
                                parameter.name(), TypeArg.class, name, parameter.name(), field));
                    }
                    return Optional.of(CodeBlock.of("$L.$L", parameter.name(), field));
                }
            }
        }
        return Optional.empty();
    }

    private static CodeBlock typeArgFor(ShimClass shim, VertxGenMethod method, ResolvedType type, int depth) {
        Optional<CodeBlock> held = heldTypeArg(shim, method, type);
        if (held.isPresent()) {
            return held.get();
        }
        if (!shim.isVertxGen(type)) {
            return CodeBlock.of("$T.unknown()", TypeArg.class);
        }

        // Each nesting level needs its own lambda parameter name
        String o = depth == 0 ? "__o" : "__o" + (depth + 1);
        return CodeBlock.of("""
                new $T<$T>(
                    $L -> $L,
                    $L -> $L.getDelegate()
                )""",
                TypeArg.class, shimTypeName(shim, type),
                o, newInstance(shim, method, type, o, depth + 1),
                o, o);
    }

    private static CodeBlock newInstance(ShimClass shim, VertxGenMethod method, ResolvedType type, String expression,
            int depth) {
        CodeBlock.Builder call = CodeBlock.builder();
        if (TypeUtils.isParameterizedType(type)) {
            // The delegate is raw, so newInstance returns a raw shim
            call.add("($T) ", shimTypeName(shim, type));
        }
        call.add("$L.newInstance(($L)$L",
                shim.getVertxGen(type).getShimClassName(), type.asReferenceType().getQualifiedName(), expression);
        if (TypeUtils.isParameterizedType(type)) {
            for (ResolvedType argument : TypeUtils.getTypeParameters(type)) {
                call.add(", $L", typeArgFor(shim, method, argument, depth));
            }
        }
        return call.add(")").build();
    }

    private static TypeName shimTypeName(ShimClass shim, ResolvedType type) {
        return JavaType.of(TypeDescriber.safeDescribeType(shim.convert(type))).toTypeName();
    }
}
