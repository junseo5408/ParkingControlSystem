package parking.app;

import java.io.File;
import java.io.IOException;

import parking.common.ConsoleIO;
import parking.common.EventLog;

/**
 * 시뮬레이터 창과 실시간 로그 창을 새 콘솔 창으로 띄운다 (Windows 전용).
 * - 창이 오류로 바로 닫히지 않도록 cmd /k 로 띄워서, 문제가 생기면 오류 메시지가 창에 남게 한다.
 * - 경로에 한글·공백이 있어도 되도록 로그 파일은 작업 폴더 기준 상대 경로로 넘긴다.
 * 자동 실행이 안 되면 simulator.bat, log.bat 으로 직접 열 수 있다.
 */
final class WindowLauncher {
    private WindowLauncher() {}

    static void launch(int port) {
        String java = ProcessHandle.current().info().command().orElse("java");
        String cp = System.getProperty("java.class.path");
        String logRel = EventLog.FILE.toString();                       // logs\system.log
        File workDir = new File(System.getProperty("user.dir"));

        if (!isWindows()) {
            ConsoleIO.println("[안내] Windows가 아니라서 창을 자동으로 띄우지 않습니다. 다른 터미널에서 실행하세요:");
            ConsoleIO.println("  시뮬레이터: java -cp " + cp + " parking.simulator.SimulatorApp " + port);
            ConsoleIO.println("  실시간 로그: tail -f " + EventLog.FILE.toAbsolutePath());
            return;
        }
        boolean sim = start(workDir, "Parking Simulator",
                "cmd", "/k", java, "-cp", cp, "parking.simulator.SimulatorApp", String.valueOf(port));
        boolean log = start(workDir, "System Log",
                "powershell", "-NoExit", "-ExecutionPolicy", "Bypass", "-Command",
                "Get-Content -LiteralPath '" + logRel + "' -Wait -Encoding UTF8");
        ConsoleIO.println("[안내] 시뮬레이터 창 " + (sim ? "실행" : "실행 실패") + ", 로그 창 " + (log ? "실행" : "실행 실패")
                + "  (창이 안 보이면 simulator.bat / log.bat 을 직접 실행하세요)");
    }

    static boolean isWindows() {
        return System.getProperty("os.name").toLowerCase().contains("win");
    }

    /** 관리자 프로그램 자신을 새 콘솔 창에서 다시 실행 (--in-window). */
    static boolean relaunchAdminWindow() {
        String java = ProcessHandle.current().info().command().orElse("java");
        String cp = System.getProperty("java.class.path");
        return start(new File(System.getProperty("user.dir")), "Parking Admin",
                "cmd", "/k", java, "-cp", cp, ParkingSystemApp.class.getName(), "--in-window");
    }

    private static boolean start(File workDir, String title, String... command) {
        String[] full = new String[command.length + 4];
        full[0] = "cmd";
        full[1] = "/c";
        full[2] = "start";
        full[3] = "\"" + title + "\"";
        System.arraycopy(command, 0, full, 4, command.length);
        try {
            new ProcessBuilder(full).directory(workDir).start();
            return true;
        } catch (IOException e) {
            EventLog.log("SYS", title + " 창 실행 실패: " + e.getMessage());
            return false;
        }
    }
}
