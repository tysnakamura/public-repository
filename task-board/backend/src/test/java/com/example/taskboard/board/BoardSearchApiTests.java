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
import org.springframework.transaction.annotation.Transactional;

import com.example.taskboard.TestcontainersConfiguration;

/**
 * カードの検索（GET /api/boards/{id}?q=...）。マイボードは
 * To Do=[レポートを書く(説明:第3章まで), 歯医者を予約する(説明:来週の平日午後), 請求書を送る]、
 * Doing=[APIの設計書を読む(説明:06-api-design.md), READ APIを実装する(説明:ボード・列・カード)]、Done=[要件定義を確定する]。
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Transactional
class BoardSearchApiTests {

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcClient jdbc;

	private String url(String board) {
		long id = jdbc.sql("SELECT id FROM boards WHERE name = :n").param("n", board).query(Long.class).single();
		return "/api/boards/" + id;
	}

	@Test
	void タイトルに含むカードだけが列ごとに返り_列は全て残る() throws Exception {
		mvc.perform(get(url("マイボード")).param("q", "請求書"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.columns.length()").value(3))
				.andExpect(jsonPath("$.columns[0].cards.length()").value(1))
				.andExpect(jsonPath("$.columns[0].cards[0].title").value("請求書を送る"))
				.andExpect(jsonPath("$.columns[1].cards.length()").value(0))
				.andExpect(jsonPath("$.columns[2].cards.length()").value(0));
	}

	@Test
	void 説明文に含むカードも見つかる() throws Exception {
		mvc.perform(get(url("マイボード")).param("q", "第3章"))
				.andExpect(jsonPath("$.columns[0].cards.length()").value(1))
				.andExpect(jsonPath("$.columns[0].cards[0].title").value("レポートを書く"));
	}

	@Test
	void 英字は大文字小文字を区別せず_position順で返る() throws Exception {
		mvc.perform(get(url("マイボード")).param("q", "api"))
				.andExpect(jsonPath("$.columns[1].cards.length()").value(2))
				.andExpect(jsonPath("$.columns[1].cards[0].title").value("APIの設計書を読む"))
				.andExpect(jsonPath("$.columns[1].cards[1].title").value("READ APIを実装する"))
				.andExpect(jsonPath("$.columns[0].cards.length()").value(0));
	}

	@Test
	void 前後の空白は無視し_空白だけなら絞り込まない() throws Exception {
		mvc.perform(get(url("マイボード")).param("q", "  請求書  "))
				.andExpect(jsonPath("$.columns[0].cards.length()").value(1));
		mvc.perform(get(url("マイボード")).param("q", "   "))
				.andExpect(jsonPath("$.columns[0].cards.length()").value(3))
				.andExpect(jsonPath("$.columns[1].cards.length()").value(2));
		mvc.perform(get(url("マイボード")))
				.andExpect(jsonPath("$.columns[2].cards.length()").value(1));
	}

	@Test
	void 該当なしは全ての列が空で返る() throws Exception {
		mvc.perform(get(url("マイボード")).param("q", "存在しない語"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.columns.length()").value(3))
				.andExpect(jsonPath("$.columns[0].cards.length()").value(0))
				.andExpect(jsonPath("$.columns[1].cards.length()").value(0))
				.andExpect(jsonPath("$.columns[2].cards.length()").value(0));
	}

	@Test
	void パーセントとアンダースコアは文字として検索される() throws Exception {
		mvc.perform(get(url("マイボード")).param("q", "%"))
				.andExpect(jsonPath("$.columns[0].cards.length()").value(0))
				.andExpect(jsonPath("$.columns[1].cards.length()").value(0));
		mvc.perform(get(url("マイボード")).param("q", "_"))
				.andExpect(jsonPath("$.columns[0].cards.length()").value(0));
		jdbc.sql("""
				INSERT INTO cards (column_id, title, position)
				SELECT id, '達成率100%_確認', 9 FROM columns WHERE name = 'To Do' AND board_id =
				  (SELECT id FROM boards WHERE name = 'マイボード')
				""").update();
		mvc.perform(get(url("マイボード")).param("q", "100%_"))
				.andExpect(jsonPath("$.columns[0].cards.length()").value(1))
				.andExpect(jsonPath("$.columns[0].cards[0].title").value("達成率100%_確認"));
	}

	@Test
	void 検索は他のボードのカードを含まない_100文字を超えると400() throws Exception {
		mvc.perform(get(url("プライベート")).param("q", "請求書"))
				.andExpect(jsonPath("$.columns[0].cards.length()").value(0));
		mvc.perform(get(url("マイボード")).param("q", "あ".repeat(101)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("検索語は100文字以内で入力してください"));
		mvc.perform(get(url("マイボード")).param("q", "あ".repeat(100)))
				.andExpect(status().isOk());
	}

}
