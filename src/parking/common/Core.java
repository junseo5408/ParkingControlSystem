package parking.common;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Supplier;

/**
 * 업무 로직 실행 스레드.
 * 시뮬레이터 이벤트(통신 스레드)와 관리자 메뉴(콘솔 스레드)가 같은 데이터를 동시에 바꾸지 않도록
 * 모든 업무 처리를 이 스레드 하나에서 순서대로 실행한다.
 */
public final class Core {
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "core");
        t.setDaemon(true);
        return t;
    });

    private Core() {}

    /** 시뮬레이터 이벤트처럼 결과를 기다리지 않는 작업. */
    public static void submit(Runnable task) {
        EXEC.submit(() -> {
            try {
                task.run();
            } catch (RuntimeException e) {
                EventLog.log("ERROR", e.getClass().getSimpleName() + ": " + e.getMessage());
            }
        });
    }

    /** 관리자 메뉴처럼 결과가 필요한 작업. 업무 예외는 그대로 다시 던진다. */
    public static <T> T call(Supplier<T> task) {
        Future<T> f = EXEC.submit(task::get);
        try {
            return f.get();
        } catch (ExecutionException e) {
            if (e.getCause() instanceof RuntimeException re) throw re;
            throw new IllegalStateException(e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    public static void run(Runnable task) {
        call(() -> { task.run(); return null; });
    }
}
