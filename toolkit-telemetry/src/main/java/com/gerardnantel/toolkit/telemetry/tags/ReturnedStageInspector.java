package com.gerardnantel.toolkit.telemetry.tags;

import java.lang.reflect.Method;
import java.lang.reflect.Type;
import java.util.concurrent.CompletionStage;

/** Finds out whether a method is declared to return a {@link CompletionStage}, and the type of the value that the stage completes with. */
public final class ReturnedStageInspector {
    private static final Type VALUE_TYPE = CompletionStage.class.getTypeParameters()[0];

    private ReturnedStageInspector() {
    }

    /** Whether the method is declared to return a stage when it is called on instances of the bean's class. */
    public static boolean returnsStage(TaggedMethod taggedMethod) {
        Method methodWithDeclaredTypes = taggedMethod.methodWithDeclaredTypes();
        Type returnType = DeclaredTypeResolver
                .resolveOnBean(methodWithDeclaredTypes.getGenericReturnType(), methodWithDeclaredTypes, taggedMethod.beanClass());
        return TypeSpecificityChecker.isAtLeastAsSpecific(returnType, CompletionStage.class);
    }

    static Type valueType(Type resolvedStageType) {
        return DeclaredTypeResolver.resolve(VALUE_TYPE, resolvedStageType, CompletionStage.class);
    }
}
