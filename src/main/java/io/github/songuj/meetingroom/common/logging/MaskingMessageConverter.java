package io.github.songuj.meetingroom.common.logging;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import ch.qos.logback.classic.pattern.MessageConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;

// 로그 메시지(%m)를 만들 때 비밀번호·토큰을 "****"로 바꾸는 변환기 (logback-spring.xml에서 %m에 연결)
// 1차 방어는 "애초에 안 찍기"(DTO toString 재정의, 요청 로그에 헤더·본문 안 찍기). 이건 빠뜨렸을 때의 안전망
//
// 규칙은 두 종류로 나눈다 → 민감 필드가 늘어도 정규식 개수는 늘지 않는다
//   - 이름으로 찾기: SENSITIVE_KEYS에 있는 필드 이름 뒤의 값. 필드가 늘면 목록에 단어만 추가
//   - 모양으로 찾기: 이름 없이 찍혀도 값의 생김새(JWT, BCrypt 등)로 알아본다. 민감한 값의 모양은 몇 개 안 된다
public class MaskingMessageConverter extends MessageConverter {

    record Rule(Pattern pattern, String replacement) { }

    // 이름으로 가릴 필드 목록 (대소문자 무시). 민감 필드가 생기면 여기에 단어만 추가한다
    static final List<String> SENSITIVE_KEYS = List.of("password", "accessToken");

    // 목록을 "(?:password|accessToken)" 한 조각으로 이어 붙인다. Pattern.quote: 이름 안의 글자를 정규식 기호가 아닌 글자 그대로 본다
    private static final String KEYS = SENSITIVE_KEYS.stream()
            .map(Pattern::quote)
            .collect(Collectors.joining("|", "(?:", ")"));

    // 위에서부터 차례로 적용한다. Pattern은 컴파일 비용이 커서 static으로 한 번만 만든다
    static final List<Rule> RULES = List.of(
            // ── 모양으로 찾기 ──
            // [1] Authorization 헤더: "Bearer " 뒤의 토큰
            new Rule(Pattern.compile("(Bearer\\s+)[A-Za-z0-9\\-_.]+"), "$1****"),
            // [2] Bearer 없이 찍힌 JWT: eyJ로 시작하고 점으로 나뉜 문자열 (헤더 {"alg"... 를 Base64로 바꾸면 eyJ로 시작)
            //     세 번째 조각(서명)은 있어도 없어도: 스프링 DEBUG는 100자에서 잘라 찍어서 점이 1개만 남는다
            new Rule(Pattern.compile("eyJ[A-Za-z0-9\\-_]*\\.[A-Za-z0-9\\-_]*(?:\\.[A-Za-z0-9\\-_]*)?"), "****"),

            // ── 이름으로 찾기 (SENSITIVE_KEYS) ──
            // [3] JSON 본문: "password":"..." 의 닫는 따옴표까지 (값 안의 \" 도 건너뜀)
            new Rule(Pattern.compile("(?i)(\"" + KEYS + "\"\\s*:\\s*\")(?:[^\"\\\\]|\\\\.)*"), "$1****"),
            // [4] toString·파라미터 모양: password=값 (쉼표·공백·괄호 앞까지)
            new Rule(Pattern.compile("(?i)(" + KEYS + "=)[^,\\s\\])}]+"), "$1****"),
            // [5] 검증 실패 메시지: on field 'password': rejected value [값]
            new Rule(Pattern.compile("(?i)(field '[^']*" + KEYS + "[^']*': rejected value \\[)[^\\]]*"), "$1****"),

            // ── 모양으로 찾기 ──
            // [6] BCrypt 해시: $2a$10$ + 53글자 (P6Spy의 INSERT 로그)
            new Rule(Pattern.compile("\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}"), "****"));

    @Override
    public String convert(ILoggingEvent event) {
        return mask(super.convert(event));
    }

    // 테스트에서 바로 부를 수 있게 static으로 분리
    public static String mask(String message) {
        if (message == null) return null;
        String result = message;
        for (Rule rule : RULES) {
            result = rule.pattern().matcher(result).replaceAll(rule.replacement());
        }
        return result;
    }
}
