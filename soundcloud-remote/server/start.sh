#!/bin/sh
# Запуск сервера SoundCloud Remote на macOS / Linux.
cd "$(dirname "$0")" || exit 1
if ! command -v node >/dev/null 2>&1; then
  echo "Не найден Node.js. Установите LTS-версию с https://nodejs.org"
  exit 1
fi
exec node server.js "$@"
