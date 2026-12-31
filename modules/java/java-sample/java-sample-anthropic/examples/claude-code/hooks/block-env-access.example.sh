#!/usr/bin/env bash
# PreToolUse hook: exit code 2 blocks the tool call and stderr tells Claude why.
command=$(jq -r '.tool_input.command // ""') || exit 2

if [[ $command =~ \.env($|[^.[:alnum:]_]) ]]; then
    echo "Commands that touch *.env files are blocked in this project." >&2
    exit 2
fi
