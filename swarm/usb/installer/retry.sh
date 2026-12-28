#!/bin/sh
# Tells that the last step failed and waits; late.sh tries again afterwards.
. /usr/share/debconf/confmodule
debconf-loadtemplate andy "$(dirname "$0")/andy.templates"
db_fset andy/retry seen false
db_input critical andy/retry || true
db_go || true
