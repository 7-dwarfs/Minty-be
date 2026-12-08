package sevendwarfs.minty.minty.transcript.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import sevendwarfs.minty.minty.common.entity.BaseTimeEntity;
import sevendwarfs.minty.minty.meeting.entity.MeetingParticipant;

@Entity
@Table(name = "transcript_segments", indexes = {
        @Index(name = "idx_transcript_segments_start", columnList = "transcript_id, start_ms")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TranscriptSegment extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transcript_id", nullable = false)
    private Transcript transcript;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "speaker_id")
    private MeetingParticipant speaker;

    @Column(nullable = false, length = 50)
    private String speakerLabel;

    @Column(nullable = false)
    private Integer startMs;

    @Column(nullable = false)
    private Integer endMs;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    public static TranscriptSegment create(Transcript transcript, MeetingParticipant speaker,
            String speakerLabel, Integer startMs, Integer endMs, String content) {
        TranscriptSegment entity = new TranscriptSegment();
        entity.transcript = transcript;
        entity.speaker = speaker;
        entity.speakerLabel = speakerLabel;
        entity.startMs = startMs;
        entity.endMs = endMs;
        entity.content = content;
        return entity;
    }
}

