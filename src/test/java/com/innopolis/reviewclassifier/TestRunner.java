package com.innopolis.reviewclassifier;

import com.innopolis.reviewclassifier.integration.ReviewApiIntegrationTest;
import com.innopolis.reviewclassifier.unit.ClassifyReviewUseCaseTest;
import com.innopolis.reviewclassifier.unit.RegexPIISanitizerTest;

public class TestRunner {
    public static void main(String[] args) {
        int passedSuites = 0;
        long totalStart = System.currentTimeMillis();

        try {
            System.out.println("=== [1/3] Running Unit Tests: RegexPIISanitizerTest ===");
            long t1 = System.currentTimeMillis();
            RegexPIISanitizerTest.runAll();
            System.out.println("PASSED (" + (System.currentTimeMillis() - t1) + " ms)\n");
            passedSuites++;

            System.out.println("=== [2/3] Running Unit Tests: ClassifyReviewUseCaseTest ===");
            long t2 = System.currentTimeMillis();
            ClassifyReviewUseCaseTest.runAll();
            System.out.println("PASSED (" + (System.currentTimeMillis() - t2) + " ms)\n");
            passedSuites++;

            System.out.println("=== [3/3] Running Integration Tests: ReviewApiIntegrationTest ===");
            long t3 = System.currentTimeMillis();
            ReviewApiIntegrationTest.runAll();
            System.out.println("PASSED (" + (System.currentTimeMillis() - t3) + " ms)\n");
            passedSuites++;

            System.out.println("==========================================");
            System.out.println("ALL TEST SUITES PASSED (" + passedSuites + "/3) in " + (System.currentTimeMillis() - totalStart) + " ms");
            System.out.println("==========================================");
        } catch (Throwable e) {
            System.err.println("TEST SUITE FAILED: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }
}
