# VictorSuite default terminal prompt (bash).
#
# Sourced at the end of $PREFIX/etc/bash.bashrc through the "vs-prompt" block that
# VictorSuite writes on app start. ~/.bashrc is read after etc/bash.bashrc, so a PS1
# set there still wins. The prompt is drawn by a command substitution inside PS1, so
# it does not depend on PROMPT_COMMAND and keeps working if ~/.bashrc sets one.
#
# Shows:  <exit status>  V-Suite@user|V-Suite@root  <short dir>  (<git branch>[*])  $ or #
# Colors: dark neon fleet palette, cyan #00E5FF and magenta #FF2BD6 (root label in magenta).
#
# Turn it off: create ~/.victorsuite/no-default-prompt, or put
#   export VICTORSUITE_PROMPT=off
# in ~/.bashrc (or set your own PS1 there).

if [[ $- == *i* ]] && [ -n "${BASH_VERSION:-}" ]; then

# Pick the color depth once: truecolor, 256 colors, or plain 16 colors.
__vs_prompt_colors() {
    local depth=16
    case "${TERM:-}" in
        *256color*|*direct*) depth=256 ;;
    esac
    case "${COLORTERM:-}" in
        truecolor|24bit) depth=truecolor ;;
    esac
    case "${TERM:-}" in
        dumb|'') depth=none ;;
    esac
    [ -n "${VS_PROMPT_COLOR:-}" ] && depth="$VS_PROMPT_COLOR"
    case "$depth" in
        truecolor)
            __VS_C_CYAN=$'\001\e[38;2;0;229;255m\002'
            __VS_C_MAGENTA=$'\001\e[38;2;255;43;214m\002'
            __VS_C_SOFT=$'\001\e[38;2;150;170;200m\002'
            ;;
        256)
            __VS_C_CYAN=$'\001\e[38;5;45m\002'
            __VS_C_MAGENTA=$'\001\e[38;5;200m\002'
            __VS_C_SOFT=$'\001\e[38;5;146m\002'
            ;;
        none)
            __VS_C_CYAN='' __VS_C_MAGENTA='' __VS_C_SOFT=''
            __VS_C_RESET=''
            return 0
            ;;
        *)
            __VS_C_CYAN=$'\001\e[96m\002'
            __VS_C_MAGENTA=$'\001\e[95m\002'
            __VS_C_SOFT=$'\001\e[37m\002'
            ;;
    esac
    __VS_C_RESET=$'\001\e[0m\002'
}

# Shorten $PWD like \w with PROMPT_DIRTRIM=2: ~ for $HOME, keep the last two parts.
# shellcheck disable=SC2088 # literal ~ is the displayed home marker, not an expansion
__vs_prompt_dir() {
    local p="${PWD:-}" home="${HOME:-}"
    if [ -n "$home" ] && [ "$home" != / ]; then
        if [ "$p" = "$home" ]; then
            printf '~'
            return 0
        fi
        case "$p" in
            "$home"/*) p="~${p#"$home"}" ;;
        esac
    fi
    local trim="${PROMPT_DIRTRIM:-2}"
    case "$trim" in ''|*[!0-9]*) trim=2 ;; esac
    if [ "$trim" -gt 0 ]; then
        local lead='' rest="$p"
        case "$rest" in
            '~/'*) lead='~/'; rest="${rest#\~/}" ;;
            /*) lead='/'; rest="${rest#/}" ;;
        esac
        local -a parts=()
        local IFS='/'
        read -r -a parts <<< "$rest"
        unset IFS
        local n=${#parts[@]}
        if [ "$n" -gt "$trim" ]; then
            local out='' i
            for (( i = n - trim; i < n; i++ )); do
                out="$out/${parts[i]}"
            done
            p="${lead}...${out}"
            case "$lead" in '~/'|'') p="${lead}...${out}" ;; esac
        fi
    fi
    printf '%s' "$p"
}

# Git branch (or short commit when detached) plus * when the tree is dirty.
# Cheap: skips optional locks, gives up after about a second, silent when git is missing.
__vs_prompt_git() {
    command -v git >/dev/null 2>&1 || return 0
    local -a g=(git --no-optional-locks)
    command -v timeout >/dev/null 2>&1 && g=(timeout 1 "${g[@]}")
    GIT_OPTIONAL_LOCKS=0 "${g[@]}" rev-parse --is-inside-work-tree >/dev/null 2>&1 || return 0
    local branch
    branch="$(GIT_OPTIONAL_LOCKS=0 "${g[@]}" symbolic-ref --quiet --short HEAD 2>/dev/null)" ||
        branch="$(GIT_OPTIONAL_LOCKS=0 "${g[@]}" rev-parse --short HEAD 2>/dev/null)" || return 0
    [ -n "$branch" ] || return 0
    local dirty=''
    [ -n "$(GIT_OPTIONAL_LOCKS=0 "${g[@]}" status --porcelain --untracked-files=normal 2>/dev/null | head -n 1)" ] && dirty='*'
    # Keep branch names from being read as prompt escapes.
    branch="${branch//\\//}"
    printf ' (%s%s)' "$branch" "$dirty"
}

# Draws the prompt. Runs inside PS1 as $(...), where $? is still the exit status of
# the previous command. Non-printing sequences are wrapped in \001 / \002 (what \[ \]
# become), because \[ \] written by a command substitution would show up literally.
__vs_prompt_build() {
    local status=$1
    local root=0
    [ "${EUID:-$(id -u)}" = 0 ] && root=1

    local label label_color char
    if [ "$root" = 1 ]; then
        label='V-Suite@root'; label_color="$__VS_C_MAGENTA"; char='#'
    else
        label='V-Suite@user'; label_color="$__VS_C_CYAN"; char='$'
    fi

    local state state_color
    if [ "$status" = 0 ]; then
        state='ok'; state_color="$__VS_C_CYAN"
    else
        state="x$status"; state_color="$__VS_C_MAGENTA"
    fi

    local dir git_part out
    dir="$(__vs_prompt_dir)"
    git_part="$(__vs_prompt_git)"

    out="${state_color}${state}${__VS_C_RESET} ${label_color}${label}${__VS_C_RESET} ${__VS_C_SOFT}${dir}${__VS_C_RESET}"
    [ -n "$git_part" ] && out+="${__VS_C_MAGENTA}${git_part}${__VS_C_RESET}"
    out+=" ${label_color}${char}${__VS_C_RESET} "
    printf '%s' "$out"
}

# Previous Termux prompt, used when the default prompt is turned off.
__vs_prompt_stock() {
    local root=0
    [ "${EUID:-$(id -u)}" = 0 ] && root=1
    if [ "$root" = 1 ]; then
        printf '%s' "${__VS_C_STOCK_DIR}$(__vs_prompt_dir)${__VS_C_RESET} ${__VS_C_STOCK_CHAR}#${__VS_C_RESET} "
    else
        printf '%s' "${__VS_C_STOCK_DIR}$(__vs_prompt_dir)${__VS_C_RESET} ${__VS_C_STOCK_CHAR}\$${__VS_C_RESET} "
    fi
}

__vs_prompt_render() {
    local status=$?
    case "${VICTORSUITE_PROMPT:-}" in
        off|OFF|0|no|false|disabled) __vs_prompt_stock; return 0 ;;
    esac
    if [ -e "${HOME:-/nonexistent}/.victorsuite/no-default-prompt" ]; then
        __vs_prompt_stock
        return 0
    fi
    __vs_prompt_build "$status"
}

__vs_prompt_colors
if [ -n "$__VS_C_RESET" ]; then
    __VS_C_STOCK_DIR=$'\001\e[0;32m\002'
    __VS_C_STOCK_CHAR=$'\001\e[0;97m\002'
else
    __VS_C_STOCK_DIR='' __VS_C_STOCK_CHAR=''
fi

# Only replace a stock prompt (bash default, Termux default, or empty). A PS1 that
# came from the environment or from an earlier line of etc/bash.bashrc is kept.
case "${PS1-}" in
    '\s-\v\$ '|'\[\e[0;32m\]\w\[\e[0m\] \[\e[0;97m\]\$\[\e[0m\] '|'')
        PS1='$(__vs_prompt_render)'
        ;;
esac

fi
