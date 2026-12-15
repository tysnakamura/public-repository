package com.example.taskboard.column;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

/** 列の追加・変更・削除。マイボードは3列、プライベートは2列。各テストはロールバックされる。 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Transactional
class ColumnApiTests {

	private static final MediaType JSON = MediaType.APPLICATION_JSON;

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcClient jdbc;

	private long boardId(String name) {
		return jdbc.sql("SELECT id FROM boards WHERE name = :n").param("n", name).query(Long.class).single();
	}

	private long columnId(String board, String name) {
		return jdbc.sql("""
				SELECT c.id FROM columns c JOIN boards b ON b.id = c.board_id WHERE b.name = :b AND c.name = :n
				""").param("b", board).param("n", name).query(Long.class).single();
	}

	@Test
	void 列を右端に追加できる() throws Exception {
		mvc.perform(post("/api/boards/" + boardId("マイボード") + "/columns").contentType(JSON)
				.content("{\"name\":\"  レビュー  \",\"isDone\":true}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.name").value("レビュー"))
				.andExpect(jsonPath("$.position").value(3))
				.andExpect(jsonPath("$.isDone").value(true))
				.andExpect(jsonPath("$.cards.length()").value(0));
		mvc.perform(post("/api/boards/" + boardId("マイボード") + "/columns").contentType(JSON).content("{\"name\":\"次\"}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.position").value(4))
				.andExpect(jsonPath("$.isDone").value(false));
	}

	@Test
	void 列は最大8列まで() throws Exception {
		long board = boardId("プライベート"); // 2列
		for (int i = 0; i < 6; i++) {
			mvc.perform(post("/api/boards/" + board + "/columns").contentType(JSON).content("{\"name\":\"c" + i + "\"}"))
					.andExpect(status().isCreated());
		}
		mvc.perform(post("/api/boards/" + board + "/columns").contentType(JSON).content("{\"name\":\"9列目\"}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.error").value("列は最大8列までです"));
	}

	@Test
	void 列名の検証_存在しないボードは404() throws Exception {
		String url = "/api/boards/" + boardId("マイボード") + "/columns";
		mvc.perform(post(url).contentType(JSON).content("{\"name\":\" \"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("列名を入力してください"));
		mvc.perform(post(url).contentType(JSON).content("{\"name\":\"" + "あ".repeat(21) + "\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("列名は20文字以内で入力してください"));
		mvc.perform(post("/api/boards/999999/columns").contentType(JSON).content("{\"name\":\"x\"}"))
				.andExpect(status().isNotFound());
	}

	@Test
	void 列名と完了列を変更できる_isDoneを省略すると現在の値のまま() throws Exception {
		long doing = columnId("マイボード", "Doing");
		mvc.perform(patch("/api/columns/" + doing).contentType(JSON).content("{\"name\":\"作業中\",\"isDone\":true}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("作業中"))
				.andExpect(jsonPath("$.isDone").value(true))
				.andExpect(jsonPath("$.position").value(1));
		mvc.perform(patch("/api/columns/" + doing).contentType(JSON).content("{\"name\":\"作業中2\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.isDone").value(true));
		mvc.perform(patch("/api/columns/" + doing).contentType(JSON).content("{\"name\":\"\"}"))
				.andExpect(status().isBadRequest());
		mvc.perform(patch("/api/columns/999999").contentType(JSON).content("{\"name\":\"x\"}"))
				.andExpect(status().isNotFound());
	}

	@Test
	void カードがない列は削除でき_残りのpositionが連番になる() throws Exception {
		// マイボードの To Do(0) Doing(1) Done(2)。カードを空にしてから真ん中を削除
		jdbc.sql("DELETE FROM cards WHERE column_id = :c").param("c", columnId("マイボード", "Doing")).update();
		mvc.perform(delete("/api/columns/" + columnId("マイボード", "Doing"))).andExpect(status().isNoContent());
		List<Integer> positions = jdbc.sql("SELECT position FROM columns WHERE board_id = :b ORDER BY position")
				.param("b", boardId("マイボード")).query(Integer.class).list();
		assertEquals(List.of(0, 1), positions);
		assertEquals("Done", jdbc.sql("SELECT name FROM columns WHERE board_id = :b AND position = 1")
				.param("b", boardId("マイボード")).query(String.class).single());
	}

	@Test
	void カードがある列は削除できない() throws Exception {
		mvc.perform(delete("/api/columns/" + columnId("マイボード", "To Do")))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.error").exists());
	}

	@Test
	void 最後の1列は削除できない_存在しない列は404() throws Exception {
		long board = boardId("プライベート"); // 買いたい(1件) 購入済み(1件)
		jdbc.sql("DELETE FROM cards WHERE column_id IN (SELECT id FROM columns WHERE board_id = :b)")
				.param("b", board).update();
		mvc.perform(delete("/api/columns/" + columnId("プライベート", "買いたい"))).andExpect(status().isNoContent());
		mvc.perform(delete("/api/columns/" + columnId("プライベート", "購入済み")))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.error").value("最後の1列は削除できません"));
		mvc.perform(delete("/api/columns/999999")).andExpect(status().isNotFound());
	}

}
