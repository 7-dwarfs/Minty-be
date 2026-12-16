package sevendwarfs.minty.minty.recording.service;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;

/**
 * 녹음 파일 하나에 조각을 받은 순서대로 이어 씁니다.
 * MediaRecorder의 WebM 조각은 첫 조각에만 헤더가 있고 나머지는 이어지는 데이터라서,
 * 서버는 해석하지 않고 바이트를 그대로 붙이기만 하면 재생 가능한 파일 하나가 됩니다.
 * 조각 쓰기와 연결 종료 처리가 다른 스레드에서 겹칠 수 있어 메서드를 synchronized로 묶습니다.
 */
public class RecordingFileWriter {

    private final FileChannel channel;
    private long bytesWritten;
    private int chunkCount;
    private boolean closed;

    RecordingFileWriter(FileChannel channel) {
        this.channel = channel;
    }

    public synchronized void append(ByteBuffer payload) throws IOException {
        if (closed) {
            throw new IOException("이미 닫힌 녹음 파일입니다.");
        }
        while (payload.hasRemaining()) {
            bytesWritten += channel.write(payload);
        }
        chunkCount++;
    }

    // 여러 번 불려도 한 번만 닫는다.
    public synchronized void close() throws IOException {
        if (closed) {
            return;
        }
        closed = true;
        channel.close();
    }

    public synchronized long getBytesWritten() {
        return bytesWritten;
    }

    public synchronized int getChunkCount() {
        return chunkCount;
    }
}
