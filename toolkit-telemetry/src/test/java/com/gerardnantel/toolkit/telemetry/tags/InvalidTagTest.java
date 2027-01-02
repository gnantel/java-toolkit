package com.gerardnantel.toolkit.telemetry.tags;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.lang.reflect.Method;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Tests that a mistake in a tag is rejected when the tag is prepared, with a message that says where it is. */
class InvalidTagTest {

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                    "job                     | expected key=value",
                    "={jobId}                | the key must not be empty",
                    "'my job={jobId}'        | the key must not be empty or contain spaces",
                    "job={jobId              | expected a single path",
                    "job=jobId}              | expected a single path",
                    "job={}                  | expected a single path",
                    "job=job-{jobId}         | expected a single path",
                    "job={jobId}{jobId}      | expected a single path",
                    "job={ jobId }           | expected a single path",
                    "job={jobId.}            | expected a single path",
                    "job={items[0]}          | expected a single path",
                    "job={cancel()}          | expected a single path",
                    "job={jobId.charAt(0)}   | expected a single path",
                    "job={unknown}           | the method has no parameter unknown",
                    "job={self.name}         | the method has no parameter self",
                    "job={this.unknown}      | no readable property unknown",
                    "job={this.LIMIT}        | no readable property LIMIT",
                    "job={this.cancel}       | no readable property cancel",
                    "job={this.eligible}     | no readable property eligible",
                    "job={jobId.hash}        | no readable property hash",
                    "job={this.unknown()}    | no accessible method unknown()",
                    "job={this.reset()}      | no accessible method reset()",
                    "job={this.count()}      | no accessible method count()",
                    "job={this.create()}     | no accessible method create()",
                    "job={other.secret()}    | no accessible method secret()",
                    "job={-return}           | the return value can't be read before the call"
            }
    )
    void rejectsTheTag(String tag, String reason) {
        assertThatIllegalArgumentException().isThrownBy(() -> prepare(jobServiceMethod("find"), tag))
                .withMessageContaining(tag)
                .withMessageContaining("JobService.find(")
                .withMessageContaining(reason);
    }

    @Test
    void rejectsTheReturnValueOfAVoidMethod() {
        assertThatIllegalArgumentException().isThrownBy(() -> prepare(jobServiceMethod("save"), "job={return}"))
                .withMessageContaining("the method returns nothing");
    }

    @Test
    void rejectsARepeatedKey() {
        assertThatIllegalArgumentException().isThrownBy(() -> prepare(jobServiceMethod("find"), "job={jobId}", "job=other"))
                .withMessageContaining("job=other")
                .withMessageContaining("already used");
    }

    @Test
    void rejectsParametersOfAClassCompiledWithoutTheirNames() throws NoSuchMethodException {
        Method concat = String.class.getMethod("concat", String.class);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> TagReaderFactory.prepare(TaggedMethod.withOwnTags(concat, String.class), List.of("text={str}")))
                .withMessageContaining("compile the class with -parameters");
    }

    private static void prepare(Method method, String... tags) {
        TagReaderFactory.prepare(TaggedMethod.withOwnTags(method, JobService.class), List.of(tags));
    }

    private static Method jobServiceMethod(String name) {
        try {
            return JobService.class.getDeclaredMethod(name, String.class, List.class, JobService.class);
        } catch (NoSuchMethodException e) {
            throw new AssertionError(e);
        }
    }

    /** A bean with members that tags can't use. */
    @SuppressWarnings("unused")
    private static final class JobService {
        private static final int LIMIT = 10;

        static String create() {
            return "created";
        }

        String find(String jobId, List<String> items, JobService other) {
            return jobId;
        }

        void save(String jobId, List<String> items, JobService other) {
        }

        String cancel() {
            return "cancelled";
        }

        String isEligible() {
            return "maybe";
        }

        void reset() {
        }

        int count(int minimum) {
            return minimum;
        }

        private String secret() {
            return "secret";
        }
    }
}
