#!/bin/sh
# Đăng nhập bằng tài khoản admin rồi gọi các API chính. Dùng: smoke-test.sh <địa chỉ> <mật khẩu admin>
set -eu
url=$1
jar=$(mktemp)

token() { awk '$6 == "XSRF-TOKEN" { print $7 }' "$jar"; }

curl -sS --retry 20 --retry-delay 2 --retry-all-errors -o /dev/null -c "$jar" "$url/auth/me"
curl -sSf -b "$jar" -c "$jar" -H "X-XSRF-TOKEN: $(token)" \
    --data-urlencode "username=admin" --data-urlencode "password=$2" "$url/auth/login"
curl -sSf -o /dev/null -b "$jar" -c "$jar" "$url/auth/me"

for path in /auth/mail /employees /departments /accounts /payroll-settings /contracts /audit-logs "/holidays?year=2026" "/attendance?month=2026-01" "/attendance/review?month=2026-01" /attendance/schedule "/leave?year=2026" "/leave/balances?year=2026" "/overtime?year=2026" /profile-requests "/salary?month=2026-01" "/salary/employer-costs?month=2026-01" "/stats/salary/total?month=2026-01"; do
    curl -sSf -o /dev/null -b "$jar" "$url$path"
    echo "OK $path"
done
curl -sSf "$url/" | grep -q '<div id="root">'
echo "OK trang chủ"
