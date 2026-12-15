package sevendwarfs.minty.minty.minutes.entity;

/**
 * 수정 기록의 종류입니다. AI 생성, 편집, 되돌리기, 의견을 달며 생긴 기록이 있습니다.
 */
public enum RevisionChangeType {
    AI_GENERATED,
    EDIT,
    RESTORE,
    COMMENT
}
