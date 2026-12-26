package com.gerardnantel.toolkit.telemetry.tags;

import static com.gerardnantel.toolkit.lang.exceptions.ExceptionUtils.newIllegalArgument;
import static java.util.stream.Collectors.joining;

import com.gerardnantel.toolkit.telemetry.tags.TagExpression.Literal;
import com.gerardnantel.toolkit.telemetry.tags.TagExpression.TagPath;
import com.gerardnantel.toolkit.telemetry.tags.TagExpression.Step;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.lang.reflect.Type;
import java.util.stream.IntStream;

/**
 * Turns the paths of one method's tags into method handles of type {@code (Object target, Object[] arguments, Object returnValue) Object}.
 * The return value is that of the method, or for an awaited stage the value it completes with.
 *
 * <p>
 * Steps are checked against declared types, including their type arguments. A value that is only known to be an {@link Object} could be
 * anything, so the step after it is looked up during calls instead.
 */
final class PathCompiler {
    private static final MethodType CALL = MethodType.methodType(Object.class, Object.class, Object[].class, Object.class);
    private static final int TARGET = 0;
    private static final int ARGUMENTS = 1;
    private static final int RETURN_VALUE = 2;

    private final TaggedMethod taggedMethod;
    private final boolean isStageAwaited;

    PathCompiler(TaggedMethod taggedMethod, boolean isStageAwaited) {
        this.taggedMethod = taggedMethod;
        this.isStageAwaited = isStageAwaited;
    }

    static MethodHandle compileLiteral(Literal literal) {
        return MethodHandles.dropArguments(MethodHandles.constant(Object.class, literal.text()), 0, CALL.parameterList());
    }

    MethodHandle compile(TagPath path) {
        Accessor pathAccessor = accessRoot(path.root());
        boolean isOnInstance = path.root().equals(TagPath.INSTANCE);
        for (Step step : path.steps()) {
            pathAccessor = pathAccessor.thenUnlessNull(accessStep(pathAccessor.valueType(), step, isOnInstance));
            isOnInstance = false;
        }
        return pathAccessor.handle();
    }

    private Accessor accessRoot(String root) {
        return switch (root) {
            case TagPath.INSTANCE -> new Accessor(selectFromCall(TARGET), taggedMethod.beanClass());
            case TagPath.RETURN_VALUE -> accessReturnValue();
            default -> accessParameter(root);
        };
    }

    private Accessor accessReturnValue() {
        Method methodWithDeclaredTypes = taggedMethod.methodWithDeclaredTypes();
        if (methodWithDeclaredTypes.getReturnType() == void.class) {
            throw newIllegalArgument("the method returns nothing");
        }
        Type returnType = DeclaredTypeResolver
                .resolveOnBean(methodWithDeclaredTypes.getGenericReturnType(), methodWithDeclaredTypes, taggedMethod.beanClass());
        return new Accessor(selectFromCall(RETURN_VALUE), isStageAwaited ? ReturnedStageInspector.valueType(returnType) : returnType);
    }

    private Accessor accessParameter(String name) {
        int index = indexOfParameter(name);
        Method methodWithDeclaredTypes = taggedMethod.methodWithDeclaredTypes();
        MethodHandle elementGetter = MethodHandles.arrayElementGetter(Object[].class);
        MethodHandle argumentGetter = MethodHandles.insertArguments(elementGetter, 1, index);
        return new Accessor(
                MethodHandles.filterReturnValue(selectFromCall(ARGUMENTS), argumentGetter),
                DeclaredTypeResolver.resolveOnBean(
                        methodWithDeclaredTypes.getGenericParameterTypes()[index],
                        methodWithDeclaredTypes,
                        taggedMethod.beanClass()
                )
        );
    }

    private int indexOfParameter(String name) {
        Parameter[] parameters = taggedMethod.annotatedMethod().getParameters();
        return IntStream.range(0, parameters.length)
                .filter(index -> requireNamed(parameters[index]).getName().equals(name))
                .findFirst()
                .orElseThrow(() -> newIllegalArgument("the method has no parameter {}", name));
    }

    private static Parameter requireNamed(Parameter parameter) {
        if (parameter.isNamePresent()) {
            return parameter;
        }
        throw newIllegalArgument("the parameter names are unknown, compile the class with -parameters");
    }

    private static Accessor accessStep(Type type, Step step, boolean isOnInstance) {
        if (type == Object.class) {
            return RuntimeStepReader.accessor(step);
        }
        return StepAccessorFinder.find(type, step, isOnInstance)
                .orElseThrow(() -> newIllegalArgument("{} has no {}", describe(type), describe(step)));
    }

    private static String describe(Type type) {
        return DeclaredTypeResolver.knownTypesOf(type).stream().map(Type::getTypeName).collect(joining(" & "));
    }

    private static String describe(Step step) {
        return step.isCall()
                ? "accessible method " + step + " that takes no parameters and returns a value"
                : "readable property " + step;
    }

    private static MethodHandle selectFromCall(int position) {
        MethodHandle identity = MethodHandles.identity(CALL.parameterType(position));
        return MethodHandles.permuteArguments(identity, CALL.changeReturnType(CALL.parameterType(position)), position);
    }
}
