package io.github.toanhp123.finote.data.tag.mapper

import io.github.toanhp123.finote.data.tag.local.entity.TagEntity
import io.github.toanhp123.finote.domain.tag.model.Tag

fun TagEntity.toDomain(): Tag =
    Tag(
        id = id,
        name = name,
        color = color,
        isArchived = isArchived,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
    )

fun Tag.toEntity(): TagEntity =
    TagEntity(
        id = id,
        name = name,
        color = color,
        isArchived = isArchived,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
    )
