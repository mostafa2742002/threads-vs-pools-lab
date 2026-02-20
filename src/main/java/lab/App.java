package lab;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class App {

    @FunctionalInterface
    interface Workload {
        void run() throws Exception;
    }

    private static Workload cpuWorkload(int rounds) {
        return () -> {
            long x = 0;
            for (int i = 0; i < rounds; i++) {
                x += (i * 31L) ^ (x >>> 3);
            }
            if (x == 42) {
                System.out.print("");
            }
        };
    }

    private static Workload ioWorkload(int sleepMs) {
        return () -> Thread.sleep(sleepMs);
    }

    private static long runWithNewThreadPerTask(int tasks, Workload workload) throws InterruptedException {
        long start = System.nanoTime();

        List<Thread> threads = new ArrayList<>(tasks);
        for (int i = 0; i < tasks; i++) {
            Thread t = new Thread(() -> {
                try {
                    workload.run();
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
            threads.add(t);
            t.start();
        }

        for (Thread t : threads) {
            t.join();
        }

        return System.nanoTime() - start;
    }

    private static long runWithFixedThreadPool(int tasks, int poolSize, Workload workload) throws InterruptedException {
        ExecutorService executor = Executors.newFixedThreadPool(poolSize);
        CountDownLatch latch = new CountDownLatch(tasks);

        long start = System.nanoTime();

        for (int i = 0; i < tasks; i++) {
            executor.execute(() -> {
                try {
                    workload.run();
                } catch (Exception e) {
                    // ignore for lab
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await();
        executor.shutdown();

        return System.nanoTime() - start;
    }

    private static void printResult(String label, int tasks, long nanos) {
        double seconds = nanos / 1_000_000_000.0;
        double tps = tasks / seconds;

        System.out.println(label);
        System.out.println("totalSeconds=" + seconds);
        System.out.println("tasksPerSecond=" + tps);
        System.out.println();
    }

    public static void main(String[] args) throws Exception {
        int tasks = 10_000;
        int poolSize = 8;

        // choose one workload
        Workload workload = ioWorkload(2);
        // Workload workload = cpuWorkload(2_000_000);
        int cores = Runtime.getRuntime().availableProcessors();
        System.out.println("cores=" + cores);
        // warmup
        runWithFixedThreadPool(2_000, poolSize, workload);

        long t1 = runWithNewThreadPerTask(tasks, workload);
        long t2 = runWithFixedThreadPool(tasks, poolSize, workload);

        printResult("new Thread per task", tasks, t1);
        printResult("fixed Thread Pool", tasks, t2);
    }
}