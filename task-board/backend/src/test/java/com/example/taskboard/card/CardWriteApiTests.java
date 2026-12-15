package com.example.taskboard.card;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.example.taskboard.TestcontainersConfiguration;

/** カードの追加・編集・削除API。各テストはロールバックされ、dev のテストデータを変えない。 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Transactional
class CardWriteApiTests {

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcClient jdbc;

	/** マイボードの To Do 列（カード3件: position 0,1,2）。 */
	private long todoColumn() {
		return jdbc.sql("""
				SELECT c.id FROM columns c JOIN boards b ON b.id = c.board_id
				WHERE b.name = 'マイボード' AND c.name = 'To Do'
				""").query(Long.class).single();
	}

	private long cardId(String title) {
		return jdbc.sql("SELECT id FROM cards WHERE title = :t").param("t", title).query(Long.class).single();
	}

	private static final MediaType JSON = MediaType.APPLICATION_JSON;

	@Test
	void カードを列の末尾に追加できる() throws Exception {
		mvc.perform(post("/api/columns/" + todoColumn() + "/cards").contentType(JSON)
				.content("""
						{"title":"  新しいカード  ","description":"説明","priority":"high","dueDate":"2026-12-31"}
						"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.title").value("新しいカード"))
				.andExpect(jsonPath("$.description").value("説明"))
				.andExpect(jsonPath("$.priority").value("high"))
				.andExpect(jsonPath("$.dueDate").value("2026-12-31"))
				.andExpect(jsonPath("$.position").value(3));
	}

	@Test
	void 説明と優先度と期限は省略でき_優先度はmediumになる() throws Exception {
		mvc.perform(post("/api/columns/" + todoColumn() + "/cards").contentType(JSON)
				.content("{\"title\":\"最小\"}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.description").value(""))
				.andExpect(jsonPath("$.priority").value("medium"))
				.andExpect(jsonPath("$.dueDate").doesNotExist());
	}

	@Test
	void 不正な入力は400になる() throws Exception {
		String url = "/api/columns/" + todoColumn() + "/cards";
		mvc.perform(post(url).contentType(JSON).content("{\"title\":\"   \"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("タイトルを入力してください"));
		mvc.perform(post(url).contentType(JSON).content("{\"title\":\"" + "あ".repeat(51) + "\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("タイトルは50文字以内で入力してください"));
		mvc.perform(post(url).contentType(JSON).content("{\"title\":\"a\",\"description\":\"" + "x".repeat(501) + "\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("説明文は500文字以内で入力してください"));
		mvc.perform(post(url).contentType(JSON).content("{\"title\":\"a\",\"priority\":\"urgent\"}"))
				.andExpect(status().isBadRequest());
		mvc.perform(post(url).contentType(JSON).content("{\"title\":\"a\",\"dueDate\":\"2026-02-30\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").exists());
		mvc.perform(post(url).contentType(JSON).content("not json"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void 存在しない列への追加は404() throws Exception {
		mvc.perform(post("/api/columns/999999/cards").contentType(JSON).content("{\"title\":\"a\"}"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.error").exists());
	}

	@Test
	void カードの内容を変更できる() throws Exception {
		long id = cardId("レポートを書く");
		mvc.perform(patch("/api/cards/" + id).contentType(JSON)
				.content("{\"title\":\"レポートを提出する\",\"description\":\"\",\"priority\":\"low\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(id))
				.andExpect(jsonPath("$.title").value("レポートを提出する"))
				.andExpect(jsonPath("$.description").value(""))
				.andExpect(jsonPath("$.priority").value("low"))
				.andExpect(jsonPath("$.dueDate").doesNotExist()) // 期限を省略すると解除される
				.andExpect(jsonPath("$.position").value(0));
	}

	@Test
	void 変更で優先度を省略すると現在の値のまま() throws Exception {
		mvc.perform(patch("/api/cards/" + cardId("レポートを書く")).contentType(JSON).content("{\"title\":\"x\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.priority").value("high"));
	}

	@Test
	void 変更の不正な入力は400_存在しないカードは404() throws Exception {
		mvc.perform(patch("/api/cards/" + cardId("レポートを書く")).contentType(JSON).content("{\"title\":\"\"}"))
				.andExpect(status().isBadRequest());
		mvc.perform(patch("/api/cards/999999").contentType(JSON).content("{\"title\":\"x\"}"))
				.andExpect(status().isNotFound());
	}

	@Test
	void 削除すると同じ列のpositionが連番に振り直される() throws Exception {
		// To Do は position 0=レポート, 1=歯医者, 2=請求書。真ん中を消す
		mvc.perform(delete("/api/cards/" + cardId("歯医者を予約する"))).andExpect(status().isNoContent());
		List<String> titles = jdbc.sql("SELECT title FROM cards WHERE column_id = :c ORDER BY position")
				.param("c", todoColumn()).query(String.class).list();
		org.junit.jupiter.api.Assertions.assertEquals(List.of("レポートを書く", "請求書を送る"), titles);
		List<Integer> positions = jdbc.sql("SELECT position FROM cards WHERE column_id = :c ORDER BY position")
				.param("c", todoColumn()).query(Integer.class).list();
		org.junit.jupiter.api.Assertions.assertEquals(List.of(0, 1), positions);
	}

	@Test
	void 存在しないカードの削除は404() throws Exception {
		mvc.perform(delete("/api/cards/999999")).andExpect(status().isNotFound());
	}

}
