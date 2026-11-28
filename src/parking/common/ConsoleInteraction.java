package parking.common;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * 관리자 화면(Interaction) 클래스들의 공통 부모.
 * 업무 호출을 Core 스레드에서 실행하고, 대안 흐름 예외는 메시지로 보여주는 처리를 한 곳에 모았다.
 */
public abstract class ConsoleInteraction {

    /** 업무 호출. 성공하면 결과, 대안 흐름이면 메시지 출력 후 빈 값. */
    protected <T> Optional<T> exec(Supplier<T> task) {
        try {
            return Optional.ofNullable(Core.call(task));
        } catch (BusinessException e) {
            ConsoleIO.println("  ! " + e.getMessage());
            return Optional.empty();
        }
    }

    protected boolean execVoid(Runnable task) {
        return exec(() -> { task.run(); return Boolean.TRUE; }).isPresent();
    }

    protected void title(String t) {
        ConsoleIO.println("\n──── " + t + " ────");
    }

    /** 하위 메뉴 하나를 보여준다. */
    public abstract void open();
}
