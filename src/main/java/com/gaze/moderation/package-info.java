/**
 * Admin tools. Every admin action adds a row to admin_audit_logs through {@link com.gaze.moderation.AdminAudit}; the
 * database keeps that table append-only. Photo review lives with photos, in com.gaze.photo. Reports and blocks are not
 * built yet. Tables: reports, blocked_users, admin_audit_logs.
 */
package com.gaze.moderation;
