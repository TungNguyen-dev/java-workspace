# java-pipeline

A small step pipeline with an interceptor chain, in `tungnn.tutor.java.infra.pipeline`. It has no dependency besides slf4j and knows nothing about documents or LLMs.

| Class | Role |
| --- | --- |
| `PipelineStep` | One unit of work: `name()` and `execute(PipelineContext)` |
| `StepInterceptor` | Wraps a step: `around(step, ctx, next)`; calling `next.proceed()` runs the inner interceptors and then the step, not calling it skips the step |
| `Pipeline` | Runs the steps in order; the interceptor registered first is the outermost one |
| `PipelineContext`, `ContextKey<T>` | Values shared between steps, read and written through typed keys, plus the run id and a `MetricsCollector` |
| `MetricsInterceptor` | Logs start, end and error of each step and records a `StepMetric` (name, `OK`/`ERROR`, elapsed) even when the step fails |
| `RetryInterceptor` | Retries the listed steps up to `maxAttempts` times when `retryOn` accepts the exception, with a backoff of `backoff × attempt` |

```java
var pipeline = Pipeline.builder()
        .intercept(new MetricsInterceptor())
        .intercept(new RetryInterceptor(3, Set.of("translate"), e -> e instanceof IOException, Duration.ofMillis(500)))
        .step(new IngestStep())
        .step(new TranslateStep())
        .build();
pipeline.run(new PipelineContext(UUID.randomUUID().toString()));
```

Register `MetricsInterceptor` before `RetryInterceptor` so the recorded time covers every attempt.

Used by [`tool-doc-trans-tcm-core`](../../../../tool/tool-core/tool-doc-trans-tcm-core/README.md).
