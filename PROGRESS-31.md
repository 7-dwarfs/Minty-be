# #31 회의 예약 생성·수정·취소 진행사항

> 집에서 이어서 작업하기 위한 메모입니다. PR을 만들기 전에 이 파일을 지웁니다.

- 이슈: #31 `[F-002-001] 예약 기능 / 회의 예약 생성·수정·취소 기능 구현`
- 브랜치: `feat/31-F-002-001-reservation-crud-v2`
- 이전 브랜치: `feat/31-F-002-001-reservation-crud` (커밋 `e4125e6`, `b73b4d3` 등)
- 작성일: 2026-12-11

## 현재 상태

**빌드가 실패하는 상태로 푸시했습니다.** 이유는 아래 "컴파일 오류"에 있습니다.

## 한 일

`meeting` 패키지 안에서만 작업했습니다.

| 파일 | 내용 |
| --- | --- |
| `controller/MeetingController.java` | `POST /api/meetings`, `PATCH /api/meetings/{meetingId}`, `DELETE /api/meetings/{meetingId}` 추가 |
| `dto/MeetingCreateRequestDTO.java` | 회의 예약 요청 DTO |
| `dto/MeetingUpdateRequestDTO.java` | 회의 수정 요청 DTO |
| `dto/MeetingResponseDTO.java` | 회의 응답 DTO |
| `entity/Meeting.java` | `isInternal`, `update`, `changeToRoom`, `changeToLocation`, `cancel` 메서드 추가 |
| `entity/MeetingParticipant.java` | `@GeneratedValue` 위에 주석 한 줄 추가 |
| `exception/MeetingErrorCode.java` | 회의 에러 코드 enum (`implements ErrorCode`) |
| `repository/MeetingRepository.java` | `extends JpaRepository<Meeting, Long>` 추가 |
| `repository/MeetingParticipantRepository.java` | 새로 만듦 (`JpaRepository<MeetingParticipant, Long>`) |
| `repository/MeetingRoomRepository.java` | 새로 만듦. 지금은 빈 `class` |
| `service/MeetingService.java` | 이전 브랜치의 생성·수정·취소 로직을 그대로 가져옴 |

## 정한 것

- `common` 디렉토리는 건드리지 않는다. 새 파일도 만들지 않고, 기존 파일에 추가도 하지 않는다.
- `member` 패키지에도 추가하지 않는다.
- 없는 것은 만들지 않고, 테스트가 필요한 부분은 더미데이터로 임시 테스트한다.
- `BusinessException`은 만들지 않는다. 그전까지 예외 처리는 `return`으로 빠져나오고 확인만 할 수 있게 만든다. 확인 방법(로그 등)은 아직 정하지 않았다.
- 엔티티 파일은 다른 사람도 쓰므로 추가만 한다. 기존 생성자는 바꾸지 않는다.

## 컴파일 오류 (남은 일)

1. `MeetingErrorCode`가 `common.exception.ErrorCode`를 구현하는데, `ErrorCode`가 없다.
2. `MeetingService`가 `common.exception.BusinessException`을 쓰는데, `BusinessException`이 없다.
   - 정한 대로 `return`으로 빠져나오는 방식으로 바꿔야 한다.
3. `MeetingRoomRepository`가 빈 `class`라서 `findById`가 없다.
   - 이전 브랜치처럼 `interface MeetingRoomRepository extends JpaRepository<MeetingRoom, Long>`로 바꿀지 정해야 한다.
4. `MeetingService`가 `new Meeting(meetingRoom, ...)`, `new MeetingParticipant(meeting, ParticipantRole.HOST)`를 쓰는데, v2 엔티티에는 이 생성자가 없다.
   - v2 엔티티는 `private` 생성자에 `@Builder`가 붙어 있다.
   - `Meeting`은 `host`(Member)가 꼭 있어야 한다. (`host_id`가 `nullable = false`)
   - `MeetingParticipant`는 `member`와 `inviteStatus`를 받는다. 이전 생성자의 "HOST면 ACCEPTED, 아니면 PENDING" 판단을 서비스로 옮겨야 한다.

## 다음에 정할 것

- 호스트 회원을 어디서 가져올지
  - main의 #78에서 `MemberRepository`가 `extends JpaRepository<Member, Long>`가 되어 `findById`를 쓸 수 있다. (`member`를 고치지 않아도 됨)
  - 더미 회원을 DB에 넣고 그 ID로 찾는 방식이 후보다.
- `return`으로 빠져나올 때 확인 방법 (`log.warn` 등)
- `MeetingRoomRepository`를 인터페이스로 바꿀지
