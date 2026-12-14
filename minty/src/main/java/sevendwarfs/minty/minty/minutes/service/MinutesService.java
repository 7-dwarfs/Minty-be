package sevendwarfs.minty.minty.minutes.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sevendwarfs.minty.minty.minutes.entity.Minutes;
import sevendwarfs.minty.minty.minutes.repository.MinutesRepository;

/**
 * 전사 결과를 토대로 회의록을 생성하고 수정, 재시도 및 PDF 내보내기를 처리합니다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MinutesService {

    private final MinutesRepository minutesRepository;

    public String findContent(long minutesId) {
        Minutes minutes = getMinutes(minutesId);
        return minutes.getContent();
    }

    private Minutes getMinutes(long minutesId) {
        return minutesRepository.findById(minutesId)
                .orElseThrow(() -> new IllegalArgumentException("회의록을 찾을 수 없습니다. minutesId=" + minutesId));
    }
}
