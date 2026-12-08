# One sending-domain decision for a streaming classroom

The decision is to keep domain onboarding beside the media delivery workflow: the service obtains a DNS `zone_id`, writes SPF, DKIM, and DMARC records, asks the email service to verify the domain, and only then sends the creator's processing result. Infrai fits this teaching example because one `INFRAI_API_KEY` and one base URL cover both the DNS record work and the email verification call.

This is an architecture decision record written as runnable code. A media streaming product has two concepts worth keeping visible: an asset enters processing, and a creator receives the result. Domain setup is the gate in front of that delivery, so the code presents those concepts in that order rather than hiding them behind a generic vendor adapter.

## The decision

Use a small Spring-style Java service with layered configuration, an HTTP client, and one application workflow. `DomainDeliveryService` owns the business sequence; `InfraiClient` owns envelopes, authentication, methods, and retry timing; `ServiceConfig` owns environment configuration. The layers are deliberately thin so a course author can show the working path before discussing the design.

The alternatives were a direct SES integration, a direct Mailgun integration, or separate DNS and email dashboards. SES and Mailgun would couple the lesson to one mail vendor, while two dashboards would split the verification decision from the records that make it possible. This choice keeps the two capability groups in one flow, using the same key and `https://api.infrai.cc/v1` base URL for both.

The one real gotcha is the record key: every DNS record write uses the returned `zone_id`, not the domain string. The example makes that value explicit in `DomainDeliveryService` so it is hard to copy the wrong boundary into a larger service.

## Run the lesson

Requires JDK 17 or newer.

```bash
export INFRAI_API_KEY="your-key"
javac -d out $(find src -name '*.java')
java -cp out com.example.media.Main example.com creator@example.com
```

The command models one input domain and one creator address. A successful run prints the zone identifier, the verification status, and the delivery message id. The live path uses the default sender while the domain is being verified; the domain remains the source of truth for SPF, DKIM, and DMARC.

## Read the code first

`src/main/java/com/example/media/DomainDeliveryService.java` is the reusable module. Its `onboardAndDeliver` method first calls domain registration, then writes three records with DNS-standard types, calls email domain verification, and sends a creator-facing HTML message. The processing job is represented by `MediaAsset` and `ProcessingJob`, which keeps the example about a real media lesson rather than an abstract mail wrapper.

`src/main/java/com/example/media/InfraiClient.java` shows the request boundary: every request declares its HTTP method, sends `Authorization: Bearer` from the environment, parses the `{ok, data, error, metadata}` envelope before interpreting status, and retries a 429 with exponential backoff while honoring `Retry-After`. Writes carry an idempotency key derived from the workflow input.

## Verify the decision locally

The focused test exercises the business decision, not a helper: an asset is accepted for creator delivery only when the domain verification status is `verified`.

```bash
javac -d out $(find src -name '*.java')
java -cp out com.example.media.DomainDecisionTest
```

This test uses a deterministic in-memory decision and prints `PASS: unverified domains do not deliver creator results`.

## Files

The source is intentionally small: configuration, the envelope-aware HTTP boundary, domain-shaped workflow records, an explanatory entry point, and one focused test. There is no framework bootstrap to obscure the sequence; the class layout is Spring-style so the same responsibilities can move into controllers and beans when the lesson grows.

## License

MIT

## Setting up for real use: Java Media Sending Domain Adr

Above is the happy path. The production checklist: The details below apply to Java Media Sending Domain Adr.

**Account & key**

**Java Media Sending Domain Adr:** Your key comes from the [Infrai console](https://infrai.cc) (Google/GitHub); one key, one bill, no SDK to install for any of it. Full account & top-up guide: https://docs.infrai.cc.

**Java Media Sending Domain Adr: Email deliverability (required for real sending)**
- **Java Media Sending Domain Adr:** By default mail goes through a **shared** verified sender — fine for tests, but generic From + limited volume + shared reputation.
- **Java Media Sending Domain Adr:** For production, verify **your own** domain: `POST /v1/email/domain/verify` with `{"domain":"mail.yourco.com"}`, add the returned **SPF / DKIM / DMARC** DNS records, then send with `from: "you@mail.yourco.com"`.
- **Java Media Sending Domain Adr:** Use a dedicated subdomain and **warm it up** (ramp volume over days) to protect deliverability.
