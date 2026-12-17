package sevendwarfs.minty.minty.minutes.repository;

import java.time.LocalDateTime;
import sevendwarfs.minty.minty.minutes.entity.MinutesStatus;

public record MinutesStateView(MinutesStatus status, LocalDateTime publishedAt) {
}
