package com.example.taskboard.board;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

/** ボードの作成・名前変更・削除と、既定ボードの自動作成。各テストはロールバックされる。 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Transactional
class BoardManageApiTests {

	private static final MediaType JSON = MediaType.APPLICATION_JSON;

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcClient jdbc;

	@Autowired
	BoardService boardService;

	private long boardId(String name) {
		return jdbc.sql("SELECT id FROM boards WHERE name = :n").param("n", name).query(Long.class).single();
	}

	@Test
	void ボードを作ると既定の3列がつく() throws Exception {
		mvc.perform(post("/api/boards").contentType(JSON).content("{\"name\":\"  新ボード  \"}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.name").value("新ボード"))
				.andExpect(jsonPath("$.columns.length()").value(3))
				.andExpect(jsonPath("$.columns[0].name").value("To Do"))
				.andExpect(jsonPath("$.columns[0].position").value(0))
				.andExpect(jsonPath("$.columns[1].name").value("Doing"))
				.andExpect(jsonPath("$.columns[2].name").value("Done"))
				.andExpect(jsonPath("$.columns[2].isDone").value(true))
				.andExpect(jsonPath("$.columns[0].isDone").value(false));
		mvc.perform(get("/api/boards")).andExpect(jsonPath("$.length()").value(3));
	}

	@Test
	void ボード名の検証() throws Exception {
		mvc.perform(post("/api/boards").contentType(JSON).content("{\"name\":\"   \"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("ボード名を入力してください"));
		mvc.perform(post("/api/boards").contentType(JSON).content("{\"name\":\"" + "あ".repeat(31) + "\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("ボード名は30文字以内で入力してください"));
		mvc.perform(post("/api/boards").contentType(JSON).content("{\"name\":\"" + "あ".repeat(30) + "\"}"))
				.andExpect(status().isCreated());
		mvc.perform(patch("/api/boards/" + boardId("マイボード")).contentType(JSON).content("{}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void ボード名を変更できる_存在しないボードは404() throws Exception {
		long id = boardId("プライベート");
		mvc.perform(patch("/api/boards/" + id).contentType(JSON).content("{\"name\":\"仕事\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(id))
				.andExpect(jsonPath("$.name").value("仕事"));
		mvc.perform(get("/api/boards/" + id)).andExpect(jsonPath("$.name").value("仕事"));
		mvc.perform(patch("/api/boards/999999").contentType(JSON).content("{\"name\":\"x\"}"))
				.andExpect(status().isNotFound());
	}

	@Test
	void ボードを削除すると列とカードも消える() throws Exception {
		long id = boardId("マイボード");
		mvc.perform(delete("/api/boards/" + id)).andExpect(status().isNoContent());
		mvc.perform(get("/api/boards/" + id)).andExpect(status().isNotFound());
		assertEquals(0L, jdbc.sql("SELECT count(*) FROM columns WHERE board_id = :b").param("b", id)
				.query(Long.class).single());
		assertEquals(0L, jdbc.sql("SELECT count(*) FROM cards WHERE title = 'レポートを書く'")
				.query(Long.class).single());
	}

	@Test
	void 最後の1つのボードは削除できない() throws Exception {
		mvc.perform(delete("/api/boards/" + boardId("マイボード"))).andExpect(status().isNoContent());
		mvc.perform(delete("/api/boards/" + boardId("プライベート")))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.error").value("最後のボードは削除できません"));
		mvc.perform(get("/api/boards")).andExpect(jsonPath("$.length()").value(1));
		mvc.perform(delete("/api/boards/999999")).andExpect(status().isNotFound());
	}

	@Test
	void ボードが1つもなければ既定のボードを作り_あれば作らない() {
		boardService.ensureDefaultBoard();
		assertEquals(2L, jdbc.sql("SELECT count(*) FROM boards").query(Long.class).single());

		jdbc.sql("DELETE FROM boards").update();
		boardService.ensureDefaultBoard();
		assertEquals(1L, jdbc.sql("SELECT count(*) FROM boards").query(Long.class).single());
		BoardDetail d = boardService.getBoard(boardId("マイボード"));
		assertEquals(3, d.columns().size());
		assertEquals("Done", d.columns().get(2).name());
	}

}
