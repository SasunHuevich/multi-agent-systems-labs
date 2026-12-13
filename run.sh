#!/bin/bash

set -e

if [ -z "$1" ]; then
  echo "Использование: $0 <номер_задачи>"
  echo "Пример: $0 1"
  exit 1
fi

TASK="$1"
TASK_DIR="task_${TASK}/src"

if [ ! -d "$TASK_DIR" ]; then
  echo "Ошибка: папка $TASK_DIR не найдена"
  exit 1
fi

if [ ! -f "$TASK_DIR/Main.java" ]; then
  echo "Ошибка: файл $TASK_DIR/Main.java не найден"
  exit 1
fi

docker build --build-arg TASK="$TASK" -t mac-labs .

export DISPLAY=:0

# Разрешаем контейнерам доступ к X-серверу (одноразово для текущей сессии)
xhost + 127.0.0.1

docker run -it --rm \
  -e DISPLAY=host.docker.internal:0 \
  mac-labs

EXIT_CODE=$?

if [[ $EXIT_CODE -ne 0 && $EXIT_CODE -ne 130 ]]; then
  echo "Ошбика при запуске докер контейнера (код $EXIT_CODE)"
  echo "Если ошибка == xhost:  unable to open display ':0'"
  echo "То выполните это:"
  echo "defaults write org.xquartz.X11 nolisten_tcp -bool false && defaults write org.xquartz.X11 enable_iglx -bool true && open -a XQuartz"
fi
