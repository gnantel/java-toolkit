package com.gerardnantel.toolkit.telemetry.interception;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.Parameter;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.aop.Advisor;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Import;

/** Tests which annotation applies to a method that implements annotated interface methods, behind both kinds of proxy. */
@ParameterizedClass
@ValueSource(booleans = {true, false})
class InterfaceAnnotationTest {
    @Parameter
    private boolean isClassProxied;

    private final RecordingTelemetry telemetry = new RecordingTelemetry();

    @Test
    void readsTheTagsOfAGenericInterfaceMethodFromTheImplementation() {
        contextWith(JobHandler.class).run(context -> {
            @SuppressWarnings("unchecked")
            Handler<Job> handler = context.getBean(Handler.class);
            assertThat(AopUtils.isCglibProxy(handler)).isEqualTo(isClassProxied);
            assertThat(AopUtils.isAopProxy(handler)).isTrue();

            handler.handle(new Job("job-1"));

            assertRecordedTags("name=job-1", "region=eu", "result=done job-1");
        });
    }

    /**
     * An interface whose tags only fit its implementation: the interface doesn't know the types, and the bean names the parameter
     * differently.
     */
    interface Handler<T> {
        @Recorded({"name={item.name}", "region={this.region}", "result={return.text}"})
        Object handle(T item);
    }

    /** What the implementation handles. */
    record Job(String name) {
    }

    /** What the implementation returns. */
    record Result(String text) {
    }

    /** A bean that implements the generic method. */
    @SuppressWarnings("unused")
    static class JobHandler implements Handler<Job> {
        private final String region = "eu";

        @Override
        public Result handle(Job job) {
            return new Result("done " + job.name());
        }
    }

    @Test
    void appliesToAMethodInheritedFromAClassWithoutTheInterface() {
        assertRecordedTagsOfRun(InheritingTask.class, "from=Task");
    }

    /** An annotated interface. */
    interface Task extends Runnable {
        @Override
        @Recorded("from=Task")
        void run();
    }

    /** A class that has the method, but not the interface. */
    static class PlainBase {
        public void run() {
        }
    }

    /** A bean that only adds the interface. It is public, unlike its superclass, so the compiler generates a bridge method in it. */
    public static class InheritingTask extends PlainBase implements Task {
    }

    @Test
    void prefersTheAnnotationOfTheClass() {
        assertRecordedTagsOfRun(AnnotatedTask.class, "from=AnnotatedTask");
    }

    /** A bean whose own annotation wins, and settles which of the interfaces' annotations applies. */
    static class AnnotatedTask implements Task, OtherTask {
        @Override
        @Recorded("from=AnnotatedTask")
        public void run() {
        }
    }

    /** An interface with the same annotation, unrelated to the other one. */
    interface OtherTask {
        @Recorded("from=OtherTask")
        void run();
    }

    @Test
    void prefersTheAnnotationOfTheOverridingInterfaceMethod() {
        assertRecordedTagsOfRun(SpecialTaskBean.class, "from=SpecialTask");
    }

    /** An interface that overrides the annotated method. */
    interface SpecialTask extends Task {
        @Override
        @Recorded("from=SpecialTask")
        void run();
    }

    /** A bean that also reaches the overridden method directly. */
    static class SpecialTaskBean implements Task, SpecialTask {
        @Override
        public void run() {
        }
    }

    @Test
    void acceptsAnInterfaceReachedByTwoRoutes() {
        assertRecordedTagsOfRun(TwoRoutesTask.class, "from=Task");
    }

    /** One route to the annotated interface. */
    interface FirstRoute extends Task {
    }

    /** Another route to the annotated interface. */
    interface SecondRoute extends Task {
    }

    /** A bean that has the annotated interface twice. */
    static class TwoRoutesTask implements FirstRoute, SecondRoute {
        @Override
        public void run() {
        }
    }

    @Test
    void recordsADefaultMethodThatTheClassDoesNotOverride() {
        assertRecordedTagsOfRun(DefaultTaskBean.class, "from=DefaultTask");
    }

    /** An interface with an annotated default method. */
    interface DefaultTask extends Runnable {
        @Override
        @Recorded("from=DefaultTask")
        default void run() {
        }
    }

    /** A bean that inherits the default method. */
    static class DefaultTaskBean implements DefaultTask {
    }

    @Test
    void recordsABeanThatIsAGeneratedProxyItself() {
        Task client = (Task) Proxy
                .newProxyInstance(Task.class.getClassLoader(), new Class<?>[] {Task.class}, (proxy, method, args) -> null);

        contextWithoutBeans().withBean(Task.class, () -> client).run(context -> {
            context.getBean(Task.class).run();
            assertRecordedTags("from=Task");
        });
    }

    @Test
    void rejectsTheSameAnnotationFromUnrelatedInterfaces() {
        assertStartupFailure(ConflictingTask.class, "Conflicting @Recorded", "ConflictingTask.run()", "$Task.run()", "$OtherTask.run()");
    }

    /** A bean that doesn't choose between the annotations of its interfaces. */
    static class ConflictingTask implements Task, OtherTask {
        @Override
        public void run() {
        }
    }

    @Test
    void rejectsAnUnknownParameterInTheTagOfAnInterfaceMethod() {
        assertStartupFailure(
                TaskWithMistakenTagBean.class,
                "name={jobName}",
                "TaskWithMistakenTag.accept(",
                "TaskWithMistakenTagBean",
                "no parameter jobName"
        );
    }

    /** An interface whose tag has the name of the implementation's parameter rather than of its own. */
    interface TaskWithMistakenTag {
        @Recorded("name={jobName}")
        void accept(String name);
    }

    /** A bean that inherits the mistake. */
    static class TaskWithMistakenTagBean implements TaskWithMistakenTag {
        @Override
        public void accept(String jobName) {
        }
    }

    @ParameterizedTest
    @ValueSource(classes = {FinalTask.class, TaskWithStaticMethodBean.class})
    void rejectsAMethodThatAProxyCannotIntercept(Class<?> beanClass) {
        assertStartupFailure(beanClass, beanClass.getSimpleName(), "private, static or final");
    }

    /** A bean whose implementation of the annotated method is final. */
    static class FinalTask implements Task {
        @Override
        public final void run() {
        }
    }

    /** An interface whose annotated method is static. */
    interface TaskWithStaticMethod {
        @Recorded
        static void run() {
        }
    }

    /** A bean of the interface with the static method. */
    static class TaskWithStaticMethodBean implements TaskWithStaticMethod {
    }

    private void assertRecordedTagsOfRun(Class<? extends Runnable> beanClass, String... tags) {
        contextWith(beanClass).run(context -> {
            context.getBean(Runnable.class).run();
            assertRecordedTags(tags);
        });
    }

    private void assertRecordedTags(String... tags) {
        assertThat(telemetry.calls()).singleElement()
                .satisfies(
                        call -> assertThat(call.tags()).extracting(tag -> tag.key() + "=" + tag.value().orElseThrow())
                                .containsExactlyInAnyOrder(tags)
                );
    }

    private void assertStartupFailure(Class<?> beanClass, String... messageParts) {
        contextWith(beanClass).run(context -> assertThat(context).getFailure().hasMessageContainingAll(messageParts));
    }

    private ApplicationContextRunner contextWith(Class<?> beanClass) {
        return contextWithoutBeans().withBean(beanClass);
    }

    private ApplicationContextRunner contextWithoutBeans() {
        return new ApplicationContextRunner().withUserConfiguration(InterceptionConfiguration.class)
                .withPropertyValues("spring.aop.proxy-target-class=" + isClassProxied)
                .withBean(
                        Advisor.class,
                        () -> CallAdvisorFactory.create(telemetry, 0),
                        definition -> definition.setRole(BeanDefinition.ROLE_INFRASTRUCTURE)
                );
    }

    /** Applies the advisor to beans. */
    @Import(CallInterceptionRegistrar.class)
    static class InterceptionConfiguration {
    }
}
