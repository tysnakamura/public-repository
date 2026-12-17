package com.example.taskboard.common;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.example.taskboard.TestcontainersConfiguration;

/** Spring MVC が投げる標準の例外も、正しいステータスと {"error": ...} の形で返す。 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class ApiErrorResponseTests {

	@Autowired
	MockMvc mvc;

	@Test
	void 未対応のメソッドは405() throws Exception {
		mvc.perform(put("/api/boards"))
				.andExpect(status().isMethodNotAllowed())
				.andExpect(header().exists("Allow"))
				.andExpect(jsonPath("$.error").isNotEmpty());
	}

	@Test
	void 未対応の形式は415() throws Exception {
		mvc.perform(post("/api/boards").contentType(MediaType.TEXT_PLAIN).content("x"))
				.andExpect(status().isUnsupportedMediaType())
				.andExpect(jsonPath("$.error").isNotEmpty());
	}

	@Test
	void 存在しないパスは404() throws Exception {
		mvc.perform(get("/api/unknown"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.error").value("見つかりません"));
	}

	@Test
	void IDの形式の誤りは400() throws Exception {
		mvc.perform(get("/api/boards/abc"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("ID の形式が正しくありません"));
	}

}
