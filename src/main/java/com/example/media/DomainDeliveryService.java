package com.example.media;

import java.io.IOException;

public final class DomainDeliveryService {
    private final InfraiClient client;

    public DomainDeliveryService(InfraiClient client) {
        this.client = client;
    }

    public String onboardAndDeliver(String domain, ProcessingJob job) throws IOException, InterruptedException {
        String key = "media-domain-" + domain + "-" + job.jobId();
        String zone = client.post("/dns/domain/add", "{\"domain\":" + jsonString(domain) + "}", key);
        String zoneId = InfraiClient.value(zone, "zone_id");
        writeRecord(zoneId, "TXT", domain, "v=spf1 include:infrai.cc ~all", key + "-spf");
        writeRecord(zoneId, "CNAME", "selector1._domainkey." + domain, "selector1.dkim.infrai.cc", key + "-dkim");
        writeRecord(zoneId, "TXT", "_dmarc." + domain, "v=DMARC1; p=quarantine", key + "-dmarc");
        String verified = client.post("/email/domain/verify", "{\"domain\":" + jsonString(domain) + "}", key + "-verify");
        String status = InfraiClient.value(verified, "status");
        if (!"verified".equals(status)) throw new IllegalStateException("domain verification is " + status);
        String body = "{\"to\":" + jsonString(job.creatorEmail()) + ",\"subject\":"
                + jsonString("Processing complete: " + job.asset().title())
                + ",\"html\":\"Your lesson asset is ready.\"}";
        String sent = client.post("/email/send", body, key + "-delivery");
        return InfraiClient.value(sent, "message_id");
    }

    private void writeRecord(String zoneId, String type, String name, String content, String key)
            throws IOException, InterruptedException {
        String json = "{\"zone_id\":" + jsonString(zoneId) + ",\"record_type\":" + jsonString(type)
                + ",\"name\":" + jsonString(name) + ",\"content\":" + jsonString(content) + "}";
        client.put("/dns/record/upsert", json, key);
    }

    private static String jsonString(String value) {
        StringBuilder escaped = new StringBuilder(value.length() + 2).append('"');
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            switch (character) {
                case '"' -> escaped.append("\\\"");
                case '\\' -> escaped.append("\\\\");
                case '\b' -> escaped.append("\\b");
                case '\f' -> escaped.append("\\f");
                case '\n' -> escaped.append("\\n");
                case '\r' -> escaped.append("\\r");
                case '\t' -> escaped.append("\\t");
                default -> {
                    if (character < 0x20) {
                        escaped.append(String.format("\\u%04x", (int) character));
                    } else {
                        escaped.append(character);
                    }
                }
            }
        }
        return escaped.append('"').toString();
    }

    public static boolean canDeliver(String verificationStatus) {
        return "verified".equals(verificationStatus);
    }
}
