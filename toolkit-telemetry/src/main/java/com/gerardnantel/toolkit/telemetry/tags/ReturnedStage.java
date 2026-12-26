package com.gerardnantel.toolkit.telemetry.tags;

import java.lang.reflect.Method;
import java.lang.reflect.Type;
import java.util.concurrent.CompletionStage;

/** The {@link CompletionStage} that an asynchronous method is declared to return, and the value it completes with. */
public final class ReturnedStage {
    private static final Type VALUE_TYPE = CompletionStage.class.getTypeParameters()[0];

    private ReturnedStage() {
    }

    /** Whether the method is declared to return a stage when it is called on instances of the bean's class. */
    public static boolean isReturnedBy(TaggedMethod taggedMethod) {
        Method methodWithDeclaredTypes = taggedMethod.methodWithDeclaredTypes();
        Type returnType = DeclaredTypes
                .resolveOnBean(methodWithDeclaredTypes.getGenericReturnType(), methodWithDeclaredTypes, taggedMethod.beanClass());
        return DeclaredTypes.isAtLeastAsSpecific(returnType, CompletionStage.class);
    }

    static Type valueType(Type resolvedStageType) {
        return DeclaredTypes.resolve(VALUE_TYPE, resolvedStageType, CompletionStage.class);
    }
}
