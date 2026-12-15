package sevendwarfs.minty.minty.recording.service;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 녹음 파일을 저장 폴더(recording.storage-dir) 아래에 만듭니다.
 * DB의 recordings.file_path에는 저장 폴더 기준 상대 경로를 넣어, 폴더를 옮겨도 설정만 바꾸면 되게 합니다.
 */
@Component
public class RecordingFileStorage {

    private static final String FILE_EXTENSION = ".webm";

    private final Path storageDir;

    public RecordingFileStorage(
        @Value("${recording.storage-dir:./storage/recordings}") String storageDir
    ) {
        this.storageDir = Path.of(storageDir).toAbsolutePath().normalize();
    }

    // 파일 이름은 서버가 만들기 때문에 클라이언트 값이 경로에 들어가지 않는다(경로 조작 방지).
    public String newFilePath(Long meetingId) {
        return "meeting-" + meetingId + "/" + UUID.randomUUID() + FILE_EXTENSION;
    }

    public Path resolve(String filePath) {
        Path resolved = storageDir.resolve(filePath).normalize();
        if (!resolved.startsWith(storageDir)) {
            throw new IllegalArgumentException("저장 폴더 밖의 경로입니다.");
        }
        return resolved;
    }

    // 입장권은 한 번만 쓰이므로 같은 파일을 두 번 열 일이 없다. 이미 있으면 덮어쓰지 않고 실패시킨다.
    public RecordingFileWriter openNew(String filePath) throws IOException {
        Path file = resolve(filePath);
        Files.createDirectories(file.getParent());
        FileChannel channel = FileChannel.open(file, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        return new RecordingFileWriter(channel);
    }
}
