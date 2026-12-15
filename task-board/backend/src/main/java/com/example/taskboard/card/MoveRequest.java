package com.example.taskboard.card;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** カードの移動先。index は移動先の列での位置（0始まり）。省略または列の件数以上なら末尾。 */
public record MoveRequest(
		@NotNull(message = "移動先の列を指定してください") Long columnId,
		@Min(value = 0, message = "位置は0以上で指定してください") Integer index) {
}
