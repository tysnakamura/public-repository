package com.example.taskboard.column;

import java.util.List;

import jakarta.validation.constraints.NotNull;

/** 列の並び順。ボードの列IDを、新しい順に1回ずつ並べる。 */
public record ColumnOrderRequest(@NotNull(message = "列IDの配列を指定してください") List<Long> columnIds) {
}
