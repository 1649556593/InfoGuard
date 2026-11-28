package com.infoguard.app.core.model

enum class DocType { CONTRACT, DEVICE, NOTICE, ID, OTHER }

enum class PrivacyLevel { NORMAL, IMPORTANT, SENSITIVE }

enum class DocStatus { ACTIVE, ARCHIVED, DELETED }

enum class Source { CAMERA, GALLERY, SHARE, TEXT, FILE }

enum class ReminderType { TIME, RIGHT, ACTION }

enum class ReminderStatus { PENDING, DONE, SNOOZED, CANCELLED }

enum class AccessAction { VIEW, EDIT, EXPORT, DELETE, SHARE }
