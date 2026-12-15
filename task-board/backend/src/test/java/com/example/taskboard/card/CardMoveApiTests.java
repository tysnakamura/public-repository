package com.example.taskboard.card;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

/**
 * カードの移動・並び替え。マイボードは
 * To Do=[レポート, 歯医者, 請求書]、Doing=[API設計書, READ API]、Done=[要件定義]。
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Transactional
class CardMoveApiTests {

	private static final MediaType JSON = MediaType.APPLICATION_JSON;

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcClient jdbc;

	private long col(String board, String name) {
		return jdbc.sql("SELECT c.id FROM columns c JOIN boards b ON b.id = c.board_id WHERE b.name = :b AND c.name = :n")
				.param("b", board).param("n", name).query(Long.class).single();
	}

	private long card(String title) {
		return jdbc.sql("SELECT id FROM cards WHERE title = :t").param("t", title).query(Long.class).single();
	}

	private void move(String title, long columnId, String index) throws Exception {
		mvc.perform(post("/api/cards/" + card(title) + "/move").contentType(JSON)
				.content("{\"columnId\":" + columnId + (index == null ? "" : ",\"index\":" + index) + "}"))
				.andExpect(status().isOk());
	}

	/** 列のカードを position 順のタイトルで返し、position が 0 からの連番であることも確かめる。 */
	private List<String> titles(long columnId) {
		List<Integer> positions = jdbc.sql("SELECT position FROM cards WHERE column_id = :c ORDER BY position")
				.param("c", columnId).query(Integer.class).list();
		assertEquals(java.util.stream.IntStream.range(0, positions.size()).boxed().toList(), positions);
		return jdbc.sql("SELECT title FROM cards WHERE column_id = :c ORDER BY position")
				.param("c", columnId).query(String.class).list();
	}

	@Test
	void 別の列の指定した位置へ移動でき_移動元も連番になる() throws Exception {
		long todo = col("マイボード", "To Do"), doing = col("マイボード", "Doing");
		move("歯医者を予約する", doing, "1");
		assertEquals(List.of("APIの設計書を読む", "歯医者を予約する", "READ APIを実装する"), titles(doing));
		assertEquals(List.of("レポートを書く", "請求書を送る"), titles(todo));
	}

	@Test
	void 応答は移動後のカード() throws Exception {
		long doing = col("マイボード", "Doing");
		mvc.perform(post("/api/cards/" + card("請求書を送る") + "/move").contentType(JSON)
				.content("{\"columnId\":" + doing + ",\"index\":0}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.title").value("請求書を送る"))
				.andExpect(jsonPath("$.position").value(0));
	}

	@Test
	void 空の列の先頭と_列の末尾へ移動できる() throws Exception {
		long todo = col("マイボード", "To Do"), done = col("マイボード", "Done");
		move("レポートを書く", done, "0");
		assertEquals(List.of("レポートを書く", "要件定義を確定する"), titles(done));
		move("請求書を送る", done, null); // index 省略は末尾
		assertEquals(List.of("レポートを書く", "要件定義を確定する", "請求書を送る"), titles(done));
		assertEquals(List.of("歯医者を予約する"), titles(todo));
		// 範囲外の index も末尾
		move("歯医者を予約する", done, "99");
		assertEquals("歯医者を予約する", titles(done).get(3));
		assertEquals(List.of(), titles(todo));
	}

	@Test
	void 同じ列の中で並び替えできる() throws Exception {
		long todo = col("マイボード", "To Do");
		move("請求書を送る", todo, "0");
		assertEquals(List.of("請求書を送る", "レポートを書く", "歯医者を予約する"), titles(todo));
		move("請求書を送る", todo, "2"); // 先頭 → 末尾（自分を除いた並びでの位置）
		assertEquals(List.of("レポートを書く", "歯医者を予約する", "請求書を送る"), titles(todo));
		move("歯医者を予約する", todo, "0");
		assertEquals(List.of("歯医者を予約する", "レポートを書く", "請求書を送る"), titles(todo));
		move("歯医者を予約する", todo, "0"); // 同じ位置への移動は何も変えない
		assertEquals(List.of("歯医者を予約する", "レポートを書く", "請求書を送る"), titles(todo));
	}

	@Test
	void 別のボードの列には移動できない() throws Exception {
		mvc.perform(post("/api/cards/" + card("レポートを書く") + "/move").contentType(JSON)
				.content("{\"columnId\":" + col("プライベート", "買いたい") + ",\"index\":0}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.error").value("別のボードの列には移動できません"));
		assertEquals(3, titles(col("マイボード", "To Do")).size());
	}

	@Test
	void 存在しないカードや列は404_不正な入力は400() throws Exception {
		long todo = col("マイボード", "To Do");
		mvc.perform(post("/api/cards/999999/move").contentType(JSON).content("{\"columnId\":" + todo + "}"))
				.andExpect(status().isNotFound());
		mvc.perform(post("/api/cards/" + card("レポートを書く") + "/move").contentType(JSON).content("{\"columnId\":999999}"))
				.andExpect(status().isNotFound());
		mvc.perform(post("/api/cards/" + card("レポートを書く") + "/move").contentType(JSON).content("{}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("移動先の列を指定してください"));
		mvc.perform(post("/api/cards/" + card("レポートを書く") + "/move").contentType(JSON)
				.content("{\"columnId\":" + todo + ",\"index\":-1}"))
				.andExpect(status().isBadRequest());
	}

}
