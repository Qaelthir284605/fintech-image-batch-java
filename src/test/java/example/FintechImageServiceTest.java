package example;

public final class FintechImageServiceTest {
    public static void main(String[] args) {
        FintechImageService.PaymentEvent safe =
                new FintechImageService.PaymentEvent("lesson-001", 4_500, true);
        FintechImageService.PaymentEvent review =
                new FintechImageService.PaymentEvent("lesson-002", 150_000, true);
        check(FintechImageService.decideRisk(safe) == FintechImageService.RiskDecision.BATCH_PROCESS,
                "verified small payment should enter the batch");
        check(FintechImageService.decideRisk(review) == FintechImageService.RiskDecision.MANUAL_REVIEW,
                "large payment should pause for review");
        System.out.println("risk decision test passed");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
