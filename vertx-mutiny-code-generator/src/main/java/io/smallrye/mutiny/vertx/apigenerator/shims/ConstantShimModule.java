package io.smallrye.mutiny.vertx.apigenerator.shims;

import java.util.List;
import java.util.Map;
import java.util.Set;

import com.github.javaparser.ast.AccessSpecifier;
import com.github.javaparser.resolution.types.ResolvedType;
import com.palantir.javapoet.CodeBlock;
import com.palantir.javapoet.FieldSpec;

import io.smallrye.mutiny.vertx.apigenerator.analysis.BaseShimField;
import io.smallrye.mutiny.vertx.apigenerator.analysis.ShimClass;
import io.smallrye.mutiny.vertx.apigenerator.analysis.ShimModule;
import io.smallrye.mutiny.vertx.apigenerator.collection.VertxGenConstant;
import io.smallrye.mutiny.vertx.apigenerator.utils.TypeArgHelper;

/**
 * Handles constants.
 */
public class ConstantShimModule implements ShimModule {
    @Override
    public boolean accept(ShimClass shim) {
        return true;
    }

    @Override
    public void analyze(ShimClass shim) {
        for (VertxGenConstant constant : shim.getSource().getConstants()) {
            shim.addField(new ConstantField(this, shim, constant));
        }
    }

    public static final class ConstantField extends BaseShimField {

        private final String originalClassName;
        private final ShimClass shim;
        private boolean isVertxGen = false;
        private ResolvedType vertxGenType;

        private boolean isList;
        private boolean isSet;
        private boolean isMap;

        public ConstantField(ConstantShimModule module, ShimClass clazz, VertxGenConstant constant) {
            super(module,
                    constant.getName(),
                    clazz.convert(constant.getType()),
                    true,
                    true,
                    constant.getField().accessSpecifier().equals(AccessSpecifier.PRIVATE));
            setJavadoc(constant.getJavadoc());
            originalClassName = clazz.getSource().getFullyQualifiedName();
            shim = clazz;

            if (constant.getType().isPrimitive()) {
                return;
            }

            final String fqn = constant.getType().asReferenceType().erasure().asReferenceType().getQualifiedName();

            if (clazz.getSource().getGenerator().getCollectionResult().isVertxGen(fqn)) {
                isVertxGen = true;
                vertxGenType = constant.getType();
            } else if (fqn.equals(List.class.getName())) {
                isList = true;
                ResolvedType first = constant.getType().asReferenceType().typeParametersMap().getTypes().get(0);
                isVertxGen = clazz.getSource().getGenerator().getCollectionResult().isVertxGen(first.erasure().describe());
                vertxGenType = first;
            } else if (fqn.equals(Set.class.getName())) {
                isSet = true;
                ResolvedType first = constant.getType().asReferenceType().typeParametersMap().getTypes().get(0);
                isVertxGen = clazz.getSource().getGenerator().getCollectionResult().isVertxGen(first.erasure().describe());
                vertxGenType = first;
            } else if (fqn.equals(Map.class.getName())) {
                isMap = true;
                ResolvedType valueType = constant.getType().asReferenceType().typeParametersMap().getTypes().get(1);
                isVertxGen = clazz.getSource().getGenerator().getCollectionResult().isVertxGen(valueType.erasure().describe());
                vertxGenType = valueType;
            }

        }

        @Override
        protected void initialize(FieldSpec.Builder f) {
            CodeBlock code = CodeBlock.of("$L.$L", originalClassName, getName());
            if (isVertxGen) {
                if (isList) {
                    code = CodeBlock.of("$L.stream().map(item -> $L).collect(java.util.stream.Collectors.toList())",
                            code, newInstance("item"));
                } else if (isMap) {
                    code = CodeBlock.of(
                            "$L.entrySet().stream().collect(java.util.stream.Collectors.toMap(_e -> _e.getKey(), _e -> $L))",
                            code, newInstance("_e.getValue()"));
                } else if (isSet) {
                    code = CodeBlock.of("$L.stream().map(item -> $L).collect(java.util.stream.Collectors.toSet())",
                            code, newInstance("item"));
                } else {
                    code = newInstance(" " + code);
                }
            }
            f.initializer(code);
        }

        private CodeBlock newInstance(String expression) {
            return TypeArgHelper.newInstance(shim, null, vertxGenType, expression);
        }
    }
}
