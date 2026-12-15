package com.example.taskboard.board;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.example.taskboard.TestcontainersConfiguration;

/** dev プロファイルで投入されるテストデータ（V1000__dev_test_data.sql）を、APIから読めることを確認する。 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class BoardReadApiTests {

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcClient jdbc;

	private long boardId(String name) {
		return jdbc.sql("SELECT id FROM boards WHERE name = :name").param("name", name).query(Long.class).single();
	}

	@Test
	void ボード一覧は作成順に返る() throws Exception {
		mvc.perform(get("/api/boards"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0].name").value("マイボード"))
				.andExpect(jsonPath("$[1].name").value("プライベート"));
	}

	@Test
	void ボードは列とカードをposition昇順でまとめて返す() throws Exception {
		mvc.perform(get("/api/boards/" + boardId("マイボード")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("マイボード"))
				// 列は position 昇順（INSERT 順は To Do, Done, Doing）
				.andExpect(jsonPath("$.columns[0].name").value("To Do"))
				.andExpect(jsonPath("$.columns[1].name").value("Doing"))
				.andExpect(jsonPath("$.columns[2].name").value("Done"))
				.andExpect(jsonPath("$.columns[2].isDone").value(true))
				// カードも position 昇順（INSERT 順は 請求書, レポート, 歯医者）
				.andExpect(jsonPath("$.columns[0].cards.length()").value(3))
				.andExpect(jsonPath("$.columns[0].cards[0].title").value("レポートを書く"))
				.andExpect(jsonPath("$.columns[0].cards[0].priority").value("high"))
				.andExpect(jsonPath("$.columns[0].cards[0].dueDate").value("2026-12-20"))
				.andExpect(jsonPath("$.columns[0].cards[1].title").value("歯医者を予約する"))
				.andExpect(jsonPath("$.columns[0].cards[2].title").value("請求書を送る"))
				.andExpect(jsonPath("$.columns[0].cards[2].dueDate").doesNotExist())
				.andExpect(jsonPath("$.columns[0].cards[0].createdAt").exists());
	}

	@Test
	void 別ボードのカードは混ざらない() throws Exception {
		mvc.perform(get("/api/boards/" + boardId("プライベート")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.columns.length()").value(2))
				.andExpect(jsonPath("$.columns[0].cards[0].title").value("モニターアーム"));
	}

	@Test
	void 存在しないIDは404() throws Exception {
		mvc.perform(get("/api/boards/999999"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.error").exists());
	}

	@Test
	void IDが数値でなければ400() throws Exception {
		mvc.perform(get("/api/boards/abc"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").exists());
	}

	@Test
	void 存在しないパスは500ではなく404() throws Exception {
		mvc.perform(get("/no-such-file.ico")).andExpect(status().isNotFound());
	}

}
