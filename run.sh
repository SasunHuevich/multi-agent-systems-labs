#!/bin/bash

set -e

docker build -t mac-labs .

export DISPLAY=:0

# Разрешаем контейнерам доступ к X-серверу (одноразово для текущей сессии)
xhost + 127.0.0.1

docker run -it --rm \
  -e DISPLAY=host.docker.internal:0 \
  mac-labs
