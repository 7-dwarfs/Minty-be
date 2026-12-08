package sevendwarfs.minty.minty.transcript.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import sevendwarfs.minty.minty.common.entity.BaseTimeEntity;
import sevendwarfs.minty.minty.recording.entity.Recording;

@Entity
@Table(name = "transcripts", uniqueConstraints = {
        @UniqueConstraint(name = "uk_transcripts_recording", columnNames = "recording_id")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Transcript extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recording_id", nullable = false)
    private Recording recording;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TranscriptStatus status;

    public static Transcript create(Recording recording, TranscriptStatus status) {
        Transcript entity = new Transcript();
        entity.recording = recording;
        entity.status = status;
        return entity;
    }
}

