package example;

public final class BatchImagesExample {
    private BatchImagesExample() {}

    public static void main(String[] args) throws Exception {
        String key = System.getenv("INFRAI_API_KEY");
        if (key == null || key.isBlank()) {
            throw new IllegalStateException("Set INFRAI_API_KEY before running the example");
        }
        FintechImageService service = new FintechImageService(key, "https://api.infrai.cc");
        FintechImageService.PaymentEvent event =
                new FintechImageService.PaymentEvent("payment-edu-001", 4_500, true);
        System.out.println(service.submit(event));
    }
}
