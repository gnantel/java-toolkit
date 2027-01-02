@AGENTS.md

Claude formats each edited file with `just fmt-files` and runs `just lint` before finishing a turn (see
`.claude/settings.json`). Both hooks run through `mise exec --`.
