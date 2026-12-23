package io.github.songuj.meetingroom.common.logging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;

// 로그 전체를 잡아서 비밀번호·토큰 원문이 없는지 검색한다
// 일부러 스프링 웹 로그를 DEBUG로 켠다: 요청 본문 DTO와 검증 실패 값을 스프링이 직접 찍는 상태
// ⚠️ 실제 MySQL(meetingroom)에 붙는 테스트 (SecurityFlowTest와 같음). 이 테스트의 회원은 logtest로 시작한다
@SpringBootTest(properties = "logging.level.org.springframework.web=DEBUG")
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class LogLeakTest {

    private static final Logger log = LoggerFactory.getLogger(LogLeakTest.class);
    private static final String PASSWORD = "Leak-Check-1234";
    private static final String SHORT_PASSWORD = "Short7!";

    @Autowired MockMvc mockMvc;
    @Autowired JdbcTemplate jdbcTemplate;

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("delete from member where username like 'logtest%'");
    }

    String body(String username, String password) {
        return "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
    }

    @Test
    void 가입_로그인_토큰_요청_뒤에도_로그에_비밀번호와_토큰_원문이_없다(CapturedOutput output) throws Exception {
        // 가입 성공 / 짧은 비밀번호 (검증 실패: rejected value에 비밀번호가 들어가는 경우)
        mockMvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON).content(body("logtesta", PASSWORD)))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON).content(body("logtestb", SHORT_PASSWORD)))
                .andExpect(status().isBadRequest());

        // 로그인 → 토큰
        String json = mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(body("logtesta", PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(json, "$.accessToken");

        // 토큰을 붙인 요청 (본문이 비어 있어 400이지만, 토큰이 필터를 지나가는 게 목적). 예약 데이터가 생기지 않아 지울 것도 없다
        mockMvc.perform(post("/reservations").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());

        // 누군가 실수로 토큰을 찍었다고 가정 → 마스킹 변환기가 가려야 한다
        log.info("실수로 토큰을 찍은 경우: Bearer {}", token);

        assertThat(output.getAll())
                .contains("POST /members 201")        // 요청 로그는 찍혔고
                .doesNotContain(PASSWORD)              // 비밀번호 원문은 없고
                .doesNotContain(SHORT_PASSWORD)        // 검증 실패한 비밀번호도 없고
                .doesNotContain(token)                 // 토큰 원문도 없고
                .doesNotContain(token.substring(0, 50))   // 100자로 잘려 찍힌 토큰 앞부분도 없고 (스프링 DEBUG 응답 로그)
                .doesNotContain("$2a$");               // BCrypt 해시도 없다 (local 프로필의 P6Spy INSERT)
    }
}
