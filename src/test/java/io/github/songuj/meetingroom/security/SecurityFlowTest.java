package io.github.songuj.meetingroom.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;

import io.github.songuj.meetingroom.room.entity.Room;
import io.github.songuj.meetingroom.room.repository.RoomRepository;

// 가입 → 로그인 → 토큰으로 예약 → 남의 예약 수정·취소까지, 실제 필터 체인 + 실제 MySQL로 확인
// ⚠️ 실제 MySQL(meetingroom)에 붙는 테스트. member 테이블과 reservation.member_id가 있어야 한다 (9단계 04 [1])
// ⚠️ @Transactional을 붙이지 않는다: 요청마다 실제처럼 커밋되게 하고, 남긴 데이터는 직접 지운다
@SpringBootTest
@AutoConfigureMockMvc
class SecurityFlowTest {

    @Autowired MockMvc mockMvc;
    @Autowired JdbcTemplate jdbcTemplate;
    @Autowired RoomRepository roomRepository;
    @Autowired PasswordEncoder passwordEncoder;

    Long roomId;

    @BeforeEach
    void setUp() {
        cleanUp();   // 이전 실행이 중간에 멈춰 남긴 데이터가 있어도 시작할 수 있게
        roomId = roomRepository.save(new Room("보안테스트-" + System.nanoTime(), 4)).getId();
    }

    @AfterEach
    void tearDown() {
        cleanUp();
        jdbcTemplate.update("delete from room where id = ?", roomId);
    }

    void cleanUp() {
        // 예약(자식) → 회원(부모) 순서. 이 테스트의 회원은 아이디가 sectest로 시작한다
        jdbcTemplate.update("delete from reservation where member_id in (select id from member where username like 'sectest%')");
        jdbcTemplate.update("delete from member where username like 'sectest%'");
    }

    // ---- 도우미: 가입 / 로그인 / 예약 ----

    void signUp(String username, String password) throws Exception {
        mockMvc.perform(post("/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isCreated());
    }

    String login(String username, String password) throws Exception {
        String json = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(json, "$.accessToken");
    }

    Integer reserve(String token) throws Exception {
        String json = mockMvc.perform(post("/reservations").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomId\":" + roomId + ",\"start\":\"2030-01-01T10:00:00\",\"end\":\"2030-01-01T11:00:00\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.id");
    }

    // ---- 테스트 ----

    @Test
    void 가입하고_로그인한_토큰으로_예약하면_예약자가_나다() throws Exception {
        signUp("sectesta", "password-a");
        String token = login("sectesta", "password-a");

        mockMvc.perform(post("/reservations").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomId\":" + roomId + ",\"start\":\"2030-01-01T10:00:00\",\"end\":\"2030-01-01T11:00:00\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reservedBy").value("sectesta"));
    }

    @Test
    void 같은_아이디로_다시_가입하면_409() throws Exception {
        signUp("sectesta", "password-a");

        mockMvc.perform(post("/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"sectesta\",\"password\":\"password-b\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("이미 사용 중인 아이디입니다."));
    }

    @Test
    void 비밀번호가_틀려도_없는_아이디여도_같은_401() throws Exception {
        signUp("sectesta", "password-a");

        // 어느 쪽이 틀렸는지 알려 주지 않는다 (아이디 존재 여부를 캐내지 못하게)
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"sectesta\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("아이디 또는 비밀번호가 틀렸습니다."));

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"sectestnobody\",\"password\":\"password-a\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("아이디 또는 비밀번호가 틀렸습니다."));
    }

    @Test
    void 남의_예약은_수정도_취소도_403이고_관리자는_취소할_수_있다() throws Exception {
        signUp("sectesta", "password-a");
        signUp("sectestb", "password-b");
        String tokenA = login("sectesta", "password-a");
        String tokenB = login("sectestb", "password-b");
        Integer id = reserve(tokenA);   // A의 예약

        // B가 A의 예약 시간을 바꾸려 함 → 403
        mockMvc.perform(patch("/reservations/" + id).header("Authorization", tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"start\":\"2030-01-01T12:00:00\",\"end\":\"2030-01-01T13:00:00\",\"version\":0}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("본인 예약만 변경·취소할 수 있습니다."));

        // B가 A의 예약을 취소하려 함 → 403
        mockMvc.perform(delete("/reservations/" + id).header("Authorization", tokenB))
                .andExpect(status().isForbidden());

        // 관리자 계정은 DB에서 직접 만든다 (가입 API는 항상 USER)
        jdbcTemplate.update("insert into member (username, password, role) values (?, ?, 'ADMIN')",
                "sectestadmin", passwordEncoder.encode("password-admin"));
        String adminToken = login("sectestadmin", "password-admin");

        mockMvc.perform(delete("/reservations/" + id).header("Authorization", adminToken))
                .andExpect(status().isNoContent());
    }

    @Test
    void 빈_시간_조회는_토큰_없이_되고_예약_목록은_401() throws Exception {
        mockMvc.perform(get("/rooms/" + roomId + "/availability")
                        .param("start", "2030-01-01T10:00:00")
                        .param("end", "2030-01-01T11:00:00"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/reservations"))
                .andExpect(status().isUnauthorized());
    }
}
