package com.example.media;

public final class Main {
    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("usage: Main <domain> <creator-email>");
        ServiceConfig config = ServiceConfig.fromEnvironment();
        DomainDeliveryService service = new DomainDeliveryService(new InfraiClient(config));
        MediaAsset asset = new MediaAsset("lesson-101", "Ocean Currents", "https://media.example/lesson-101");
        ProcessingJob job = new ProcessingJob("job-101", asset, args[1]);
        String messageId = service.onboardAndDeliver(args[0], job);
        System.out.println("domain=" + args[0] + " verified; creator delivery message_id=" + messageId);
    }
}
