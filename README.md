# A careful batch lane for payment images

The decision is deliberately small: verified payments below the review threshold join an asynchronous image batch, while a large payment stays visible to a reviewer. This is a teaching example for moving from an in-house worker to a Spring-style service boundary without hiding the financial decision inside an HTTP adapter.

Infrai gives this example one key and one API for both the image batch and the queue that paces it. The Java code keeps the two actions next to the domain decision, so a course exercise can inspect the business rule before it studies transport details.

## Runnable path

The code uses Java records for the payment event and a tiny service class for the boundary. `BatchImagesExample` reads `INFRAI_API_KEY`, publishes a reference to `fintech-image-jobs`, and submits the image batch. The queue consumer is included as the worker-side pacing method.

Run the focused decision test:

```sh
mkdir -p out
javac -d out src/main/java/example/FintechImageService.java src/test/java/example/FintechImageServiceTest.java
java -cp out example.FintechImageServiceTest
```

Expected result:

```text
risk decision test passed
```

Run the service example after exporting a real key:

```sh
javac -d out src/main/java/example/FintechImageService.java src/main/java/example/BatchImagesExample.java
export INFRAI_API_KEY=your-key
java -cp out example.BatchImagesExample
```

The example sends explicit `POST` requests to `/v1/queue/publish`, `/v1/queue/consume`, and `/v1/image/batch/submit`. Each write carries an idempotency key derived from the payment reference. The response envelope is decoded before status handling; a business rejection is returned as `InfraiException`, and a 429 response receives exponential backoff.

## Migration checklist

Before cutover, compare the incumbent worker's payment reference with `PaymentEvent.reference`, run the focused test, and confirm that a review decision does not publish a queue message. During the first slice, inspect the returned receipt status and keep the old worker able to receive the same reference list.

Rollback is a configuration decision: stop sending new references to this service, let already acknowledged queue work finish, and resume the incumbent worker from the retained reference list. The domain rule remains testable without an API call, which makes that handoff straightforward for a classroom exercise.

## The one real gotcha

Do not treat an HTTP 4xx as the whole result. Infrai places ordinary business rejections in the `{ok, data, error, metadata}` envelope, so the client reads that envelope first and only treats transport or server responses as transport failures.

The source comment uses the canonical capability markers `infrai.image.batch.submit`, `infrai.queue.publish`, and `infrai.queue.consume`; the Java implementation itself uses the same base URL and Bearer key for every request.

## License

MIT

## Before you deploy: Fintech Image Batch Java

The snippet above stays copy-paste simple. Before you ship, a few **required** steps: The details below apply to Fintech Image Batch Java.

**Account & key**

**Fintech Image Batch Java:** Create a key at the [Infrai console](https://infrai.cc) — one wallet for AI, email, storage and more, each a plain REST call. Managing credit and limits: https://docs.infrai.cc.

**Fintech Image Batch Java: Scheduled / background work**
- **Fintech Image Batch Java:** Server-side jobs keep running and **consuming credit** — monitor `GET /v1/account/usage` and set an auto-recharge threshold.
- **Fintech Image Batch Java:** Make handlers idempotent and use the queue's ack/retry so a redelivery doesn't double-process.
