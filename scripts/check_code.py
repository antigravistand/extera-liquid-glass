import sys, re, pathlib

YLW, GRN, CYN, RST = "\033[1;93m", "\033[1;92m", "\033[1;96m", "\033[0m"

def check_syntax(path: pathlib.Path):
    s = path.read_text(encoding="utf-8", errors="strict")
    stack, i, n, line = [], 0, len(s), 1
    pairs = {')': '(', '}': '{', ']': '['}
    while i < n:
        c, nxt = s[i], s[i+1] if i+1 < n else ''
        if c == '\n': line += 1; i += 1; continue
        if c == '/' and nxt == '/':
            i = s.find('\n', i); i = n if i == -1 else i; continue
        if c == '/' and nxt == '*':
            end = s.find('*/', i+2)
            if end == -1: return [f"{path}:{line}: незакрытый блочный комментарий /*"]
            line += s[i:end+2].count('\n'); i = end + 2; continue
        if s[i:i+3] == '"""':
            end = s.find('"""', i+3)
            if end == -1: return [f"{path}:{line}: незакрытая многострочная строка \"\"\""]
            line += s[i:end+3].count('\n'); i = end + 3; continue
        if c in ('"', "'"):
            q = c; i += 1
            while i < n and s[i] != q:
                if s[i] == '\\': i += 2; continue
                if s[i] == '\n': return [f"{path}:{line}: незакрытая строка {q}"]
                i += 1
            if i >= n: return [f"{path}:{line}: обрыв файла внутри строки {q}"]
            i += 1; continue
        if c in '({[': stack.append((c, line))
        elif c in ')}]':
            if not stack or stack[-1][0] != pairs[c]:
                return [f"{path}:{line}: лишняя или непарная скобка '{c}'"]
            stack.pop()
        i += 1
    errs = []
    if stack: errs.append(f"{path}:{stack[-1][1]}: незакрытая скобка '{stack[-1][0]}'")
    if "liquidglass" in path.as_posix():
        if "package com.exteragram.messenger.liquidglass" not in s:
            errs.append(f"{path}:1: неверный или отсутствует package com.exteragram.messenger.liquidglass")
    m_pkg = re.search(r"^[ \t]*package\s+[^;]+;", s, re.M)
    if m_pkg and re.search(r"^[ \t]*import\s+", s[:m_pkg.start()], re.M):
        errs.append(f"{path}:1: найден import ДО строки package")
    return errs

cfg_path = pathlib.Path("TMessagesProj/src/main/java/com/exteragram/messenger/liquidglass/LiquidGlassConfig.kt")
cfg_syms = set(re.findall(r"\b(?:var|val|fun)\s+([A-Za-z0-9_]+)", cfg_path.read_text())) | {"apply", "let", "run", "also"} if cfg_path.exists() else set()

targets = [p for p in sorted(pathlib.Path("TMessagesProj/src").rglob("*.kt")) + sorted(pathlib.Path("TMessagesProj/src").rglob("*.java"))
           if "liquidglass" in p.as_posix() or p.as_posix() in sys.argv[1:]]

all_errs = []
for p in targets:
    all_errs.extend(check_syntax(p))
    if cfg_syms and p != cfg_path and p.suffix == ".kt":
        for idx, ln in enumerate(p.read_text().splitlines(), 1):
            for m in re.finditer(r"LiquidGlassConfig\.([A-Za-z0-9_]+)", ln):
                if m.group(1) not in cfg_syms:
                    all_errs.append(f"{p}:{idx}: неизвестное поле LiquidGlassConfig.{m.group(1)}")

if all_errs:
    print(f"{YLW}=== ОШИБКИ ПРОВЕРКИ ({len(all_errs)}) ==={RST}")
    for e in all_errs: print(f"{YLW}⚠ {e}{RST}")
    sys.exit(1)
print(f"{GRN}✔ CHECK_CODE OK: проверено файлов {len(targets)}, ошибок 0{RST}")

req = [
    "LiquidGlassConfig.kt", "LiquidGlassPresets.kt", "LiquidGlassShader.kt",
    "LiquidGlassSpring.kt", "LiquidGlassBackgroundDrawable.kt", "LiquidGlassSwitch.kt",
    "LiquidGlassSlider.kt", "LiquidGlassTabBar.kt", "LiquidGlassSettingsUi.kt",
    "LiquidGlassSettingsView.kt", "LiquidGlassIosConfig.kt", "LiquidGlassIosEngine.kt",
    "LiquidGlassIosUi.kt", "LiquidGlassPreferencesActivity.kt", "LiquidGlassGlobalHooks.kt", "LiquidGlassIosLayoutHelper.kt", "LiquidGlassChatHooks.kt", "LiquidGlassRuntimeAttach.kt", "LiquidGlassTabsBridge.kt", "LiquidGlassOverlayController.kt"
]
lg_dir = pathlib.Path("TMessagesProj/src/main/java/com/exteragram/messenger/liquidglass")
missing = [f for f in req if not (lg_dir / f).exists()]
if missing:
    print(f"{YLW}⚠ НЕ ХВАТАЕТ ФАЙЛОВ ({len(missing)}): {', '.join(missing)}{RST}")
