package io.github.songuj.meetingroom.common.logging;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MaskingMessageConverterTest {

    @Test
    void Bearer_토큰을_가린다() {
        assertThat(MaskingMessageConverter.mask("Authorization:\"Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIn0.abc-_123\""))
                .isEqualTo("Authorization:\"Bearer ****\"");
    }

    @Test
    void Bearer가_없어도_JWT_모양이면_가린다() {
        assertThat(MaskingMessageConverter.mask("token=eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIn0.abc-_123 end"))
                .isEqualTo("token=**** end");
    }

    @Test
    void 앞부분만_잘린_JWT도_가린다() {
        assertThat(MaskingMessageConverter.mask("[TokenResDTO[accessToken=eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwidXNl (truncated)...]"))
                .isEqualTo("[TokenResDTO[accessToken=**** (truncated)...]");
    }

    @Test
    void JSON_본문의_비밀번호를_가린다() {
        assertThat(MaskingMessageConverter.mask("payload={\"username\":\"kim01\",\"password\":\"Plain-1234\"}"))
                .isEqualTo("payload={\"username\":\"kim01\",\"password\":\"****\"}");
    }

    @Test
    void JSON_비밀번호에_공백이나_따옴표가_있어도_끝까지_가린다() {
        assertThat(MaskingMessageConverter.mask("{\"password\":\"ab, c\\\"d e\",\"username\":\"kim01\"}"))
                .isEqualTo("{\"password\":\"****\",\"username\":\"kim01\"}");
    }

    @Test
    void toString_모양의_비밀번호를_가린다() {
        assertThat(MaskingMessageConverter.mask("LoginReqDTO[username=kim01, password=Plain-1234]"))
                .isEqualTo("LoginReqDTO[username=kim01, password=****]");
    }

    @Test
    void 검증_실패_메시지의_비밀번호를_가린다() {
        assertThat(MaskingMessageConverter.mask("on field 'password': rejected value [Short7!]; codes"))
                .isEqualTo("on field 'password': rejected value [****]; codes");
    }

    @Test
    void BCrypt_해시를_가린다() {
        assertThat(MaskingMessageConverter.mask("values ('$2a$10$nVSJ8KHMeffFjPlpf0E5UOsx1lM2d1bxBL8KbsOdnuMJRenZIkRky','USER')"))
                .isEqualTo("values ('****','USER')");
    }

    @Test
    void 목록의_다른_이름도_같은_규칙으로_가린다() {
        // JWT 모양이 아닌 값이라도 이름(accessToken)이 목록에 있으면 [3]·[4]가 가린다
        assertThat(MaskingMessageConverter.mask("{\"accessToken\":\"opaque-abc123\"}"))
                .isEqualTo("{\"accessToken\":\"****\"}");
        assertThat(MaskingMessageConverter.mask("TokenResDTO[accessToken=opaque-abc123, tokenType=Bearer]"))
                .isEqualTo("TokenResDTO[accessToken=****, tokenType=Bearer]");
    }

    @Test
    void 이름의_대소문자가_달라도_가린다() {
        assertThat(MaskingMessageConverter.mask("PASSWORD=Plain-1234, AccessToken=opaque-abc123"))
                .isEqualTo("PASSWORD=****, AccessToken=****");
    }

    @Test
    void 민감_정보가_없으면_그대로_둔다() {
        String message = "POST /reservations 201 142ms member=1";
        assertThat(MaskingMessageConverter.mask(message)).isEqualTo(message);
    }
}
