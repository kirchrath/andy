---
id: TASK-54.1
title: Eigener Router für das Andy-Netz (Raspberry Pi 3)
status: In Progress
assignee: []
created_date: '2027-01-02T15:10:52Z'
updated_date: '2027-01-02T15:58:47Z'
labels:
  - v1
dependencies: []
parent_task_id: TASK-54
ordinal: 66000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Ein Raspberry Pi 3 mit OpenWrt trennt Andy vom Heimnetz und funktioniert hinter jedem Router des Internetanbieters. Entschieden am 02.01.2027: fertiges Image per Skript (swarm/router), Verwaltung nur über ein eigenes WLAN am Pi, Netz 192.168.77.0/24. Anleitung: docs/router.md. Offen: Bau auf macOS, Test auf dem echten Pi mit dem USB-Adapter und dem WLAN.
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
02.01.2027: Zweite Internetleitung über einen 4G-Router entschieden und gebaut (MOBILE_MAC, Dienst andy-uplink). Datenvolumen begrenzt: über 4G nur die Knoten, Sicherung nach S3 und Systemupdates gesperrt. In der VM geprüft; offen: Probe mit den echten Adaptern, dem 4G-Router und dem Tunnel.
<!-- SECTION:NOTES:END -->
