#!/usr/bin/env bash
set -e
exec 3<>"/dev/tcp/127.0.0.1/$1"
printf 'GET /actuator/health HTTP/1.0\r\n\r\n' >&3
read -r version status reason <&3
test "$status" = 200
