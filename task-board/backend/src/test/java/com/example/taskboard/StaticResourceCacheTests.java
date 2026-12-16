package com.example.taskboard;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/** 画面のファイルは、更新がすぐ反映されるよう、ブラウザに毎回サーバーへ確認させる。 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class StaticResourceCacheTests {

	@Autowired
	MockMvc mvc;

	@Test
	void 画面のファイルにはno_cacheが付く() throws Exception {
		for (String path : new String[] { "/index.html", "/app.js", "/api.js", "/style.css" }) {
			mvc.perform(get(path))
					.andExpect(status().isOk())
					.andExpect(header().string("Cache-Control", "no-cache"));
		}
	}

}
