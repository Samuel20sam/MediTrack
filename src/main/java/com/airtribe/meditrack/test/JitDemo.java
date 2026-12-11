package com.airtribe.meditrack.test;

import com.airtribe.meditrack.util.AIHelper;
import com.airtribe.meditrack.util.CSVUtil;
import com.airtribe.meditrack.util.Validator;

/**
 * A small CPU-bound workload made of real MediTrack code (CSV escaping, phone validation and symptom
 * matching), timed in rounds. It is used in {@code docs/JVM_Report.md} to show the JIT compiler at work:
 *
 * <pre>
 *   java -cp out com.airtribe.meditrack.test.JitDemo           (interpreter + JIT: rounds get faster)
 *   java -Xint -cp out com.airtribe.meditrack.test.JitDemo     (interpreter only: every round is slow)
 *   java -XX:+PrintCompilation -cp out com.airtribe.meditrack.test.JitDemo   (see what gets compiled)
 * </pre>
 */
public final class JitDemo {

    private static final int ROUNDS = 6;
    private static final int CALLS_PER_ROUND = 20_000;

    private JitDemo() {
    }

    /**
     * Runs the rounds and prints the time of each.
     *
     * @param args not used
     */
    public static void main(String[] args) {
        String text = "fever, cough; 100% sure\nsecond line";
        long checksum = 0;
        System.out.printf("%d rounds of %,d calls each%n", ROUNDS, CALLS_PER_ROUND);
        for (int round = 1; round <= ROUNDS; round++) {
            long start = System.nanoTime();
            for (int i = 0; i < CALLS_PER_ROUND; i++) {
                checksum += CSVUtil.unescape(CSVUtil.escape(text)).length();
                checksum += Validator.validatePhone("+91 98765-43210").length();
                checksum += AIHelper.recommendSpecializations("chest pain and breathless on stairs").size();
            }
            long millis = (System.nanoTime() - start) / 1_000_000;
            System.out.printf("round %d: %5d ms%n", round, millis);
        }
        System.out.println("checksum " + checksum);   // printed so the JIT cannot drop the work as unused
    }
}
