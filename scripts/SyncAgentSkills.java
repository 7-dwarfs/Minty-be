import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * 에이전트 스킬 원본(.agents/skills)을 Claude Code용 복사본(.claude/skills)과 같게 맞춥니다.
 *
 * <p>Codex와 Gemini CLI는 .agents/skills를 바로 읽지만, Claude Code는 .claude/skills만 읽습니다.
 * 팀원 대부분이 Windows를 쓰고 Windows의 git은 기본 설정에서 심볼릭 링크를 일반 파일로 받기 때문에,
 * 링크 대신 복사본을 커밋합니다. JDK만 있으면 Windows와 macOS에서 같은 명령으로 실행됩니다.
 *
 * <pre>
 * java scripts/SyncAgentSkills.java          복사본을 원본과 같게 만듭니다
 * java scripts/SyncAgentSkills.java --check  다른 곳을 보여 주고, 다르면 종료 코드 1로 끝납니다
 * </pre>
 *
 * <p>저장소 안 어느 폴더에서 실행해도 됩니다. 규칙: docs/CONTRIBUTING.md 2절 "AI 에이전트"
 */
public class SyncAgentSkills {

    private static final Path SOURCE = Path.of(".agents", "skills");
    private static final Path TARGET = Path.of(".claude", "skills");

    // 운영체제가 만드는 파일은 비교하거나 복사하지 않습니다.
    private static final Set<String> IGNORED_FILE_NAMES = Set.of(".DS_Store", "Thumbs.db", "desktop.ini");

    public static void main(String[] args) throws IOException {
        boolean checkOnly = Arrays.asList(args).contains("--check");
        Path root = findRepositoryRoot();
        Path source = root.resolve(SOURCE);
        Path target = root.resolve(TARGET);

        List<String> differences = compare(source, target);
        if (differences.isEmpty()) {
            System.out.println("스킬 복사본이 원본과 같습니다: " + TARGET + " = " + SOURCE);
            return;
        }

        if (checkOnly) {
            System.out.println("스킬 복사본이 원본과 다릅니다. 'java scripts/SyncAgentSkills.java'를 실행해 주세요.");
            differences.forEach(difference -> System.out.println("  " + difference));
            System.exit(1);
        }

        int copiedFileCount = mirror(source, target);
        System.out.println("스킬 복사본을 원본과 같게 맞췄습니다 (파일 " + copiedFileCount + "개). 바뀐 내용:");
        differences.forEach(difference -> System.out.println("  " + difference));
    }

    /** 현재 폴더에서 위로 올라가며 .agents/skills가 있는 폴더를 찾습니다. */
    private static Path findRepositoryRoot() {
        Path current = Path.of("").toAbsolutePath();
        while (current != null) {
            if (Files.isDirectory(current.resolve(SOURCE))) {
                return current;
            }
            current = current.getParent();
        }
        System.err.println("스킬 원본 폴더(" + SOURCE + ")를 찾지 못했습니다. 저장소 안에서 실행해 주세요.");
        System.exit(2);
        return null;
    }

    private static List<String> compare(Path source, Path target) throws IOException {
        Map<String, Path> sourceFiles = listFiles(source);
        Map<String, Path> targetFiles = Files.isDirectory(target) && !Files.isSymbolicLink(target)
                ? listFiles(target)
                : Map.of();

        Set<String> allPaths = new TreeSet<>(sourceFiles.keySet());
        allPaths.addAll(targetFiles.keySet());

        List<String> differences = new ArrayList<>();
        for (String path : allPaths) {
            Path sourceFile = sourceFiles.get(path);
            Path targetFile = targetFiles.get(path);
            if (targetFile == null) {
                differences.add("복사본에 없음: " + path);
            } else if (sourceFile == null) {
                differences.add("원본에 없음(복사본에서 지울 파일): " + path);
            } else if (!sameContent(sourceFile, targetFile)) {
                differences.add("내용이 다름: " + path);
            }
        }
        return differences;
    }

    /** 폴더 안의 모든 파일을 "스킬 이름/파일" 형태의 상대 경로(구분자 /)로 모읍니다. */
    private static Map<String, Path> listFiles(Path directory) throws IOException {
        Map<String, Path> files = new TreeMap<>();
        try (Stream<Path> paths = Files.walk(directory)) {
            paths.filter(Files::isRegularFile)
                    .filter(path -> !IGNORED_FILE_NAMES.contains(path.getFileName().toString()))
                    .forEach(path -> files.put(directory.relativize(path).toString().replace('\\', '/'), path));
        }
        return files;
    }

    /** Windows의 git이 줄바꿈을 CRLF로 바꿔 받아도 같은 파일로 봅니다. */
    private static boolean sameContent(Path first, Path second) throws IOException {
        return Arrays.equals(normalizeLineEndings(Files.readAllBytes(first)),
                normalizeLineEndings(Files.readAllBytes(second)));
    }

    private static byte[] normalizeLineEndings(byte[] content) {
        byte[] normalized = new byte[content.length];
        int length = 0;
        for (int i = 0; i < content.length; i++) {
            boolean crBeforeLf = content[i] == '\r' && i + 1 < content.length && content[i + 1] == '\n';
            if (!crBeforeLf) {
                normalized[length++] = content[i];
            }
        }
        return Arrays.copyOf(normalized, length);
    }

    /** 복사본 폴더를 지우고 원본을 그대로 복사합니다. 복사본 폴더가 링크이면 링크만 지웁니다. */
    private static int mirror(Path source, Path target) throws IOException {
        deleteTarget(target);
        Map<String, Path> sourceFiles = listFiles(source);
        for (Map.Entry<String, Path> entry : sourceFiles.entrySet()) {
            Path copy = target.resolve(entry.getKey());
            Files.createDirectories(copy.getParent());
            Files.copy(entry.getValue(), copy);
        }
        return sourceFiles.size();
    }

    private static void deleteTarget(Path target) throws IOException {
        if (Files.isSymbolicLink(target) || Files.isRegularFile(target)) {
            Files.delete(target);
            return;
        }
        if (!Files.exists(target)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(target)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
        }
    }
}
