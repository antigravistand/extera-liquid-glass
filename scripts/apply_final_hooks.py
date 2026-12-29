from pathlib import Path
import re

YLW, GRN, RST = "\033[1;93m", "\033[1;92m", "\033[0m"

def add_import(code: str, imp_line: str) -> str:
    if imp_line in code: return code
    m = re.search(r"^package\s+[^;]+;\s*\n", code)
    return code[:m.end()] + imp_line + "\n" + code[m.end():] if m else imp_line + "\n" + code

def patch_base_fragment():
    p = Path("TMessagesProj/src/main/java/org/telegram/ui/ActionBar/BaseFragment.java")
    s = p.read_text(encoding="utf-8")
    if "LiquidGlassRuntimeAttach.attachToFragment" in s:
        print(f"{GRN}✔ BaseFragment already patched{RST}"); return
    m = re.search(r"(public\s+void\s+onResume\s*\(\s*\)\s*\{\s*\n)", s)
    if not m or "fragmentView" not in s or "actionBar" not in s:
        print(f"{YLW}⚠ BaseFragment: якорь onResume не совпал, пропущено{RST}"); return
    s = add_import(s, "import com.exteragram.messenger.liquidglass.LiquidGlassRuntimeAttach;")
    s = s.replace(m.group(1), m.group(1) + "        LiquidGlassRuntimeAttach.attachToFragment(fragmentView, actionBar);\n", 1)
    p.write_text(s, encoding="utf-8")
    print(f"{GRN}✔ BaseFragment patched OK (все экраны подключены){RST}")

def patch_dialogs():
    p = Path("TMessagesProj/src/main/java/org/telegram/ui/DialogsActivity.java")
    s = p.read_text(encoding="utf-8")
    if "LiquidGlassRuntimeAttach.attachTabOverlay" in s:
        print(f"{GRN}✔ DialogsActivity already patched{RST}"); return
    m = re.search(r"([ \t]*contentView\.addView\(filterTabsView,[^\n]+\n)", s)
    if not m:
        print(f"{YLW}⚠ DialogsActivity: якорь contentView.addView(filterTabsView не найден{RST}"); return
    s = add_import(s, "import com.exteragram.messenger.liquidglass.LiquidGlassRuntimeAttach;")
    s = s.replace(m.group(1), m.group(1) + "            LiquidGlassRuntimeAttach.attachTabOverlay(filterTabsView, contentView, 20f);\n", 1)
    p.write_text(s, encoding="utf-8")
    print(f"{GRN}✔ DialogsActivity patched OK (вкладки Liquid Glass){RST}")

def patch_bottom_sheet():
    p = Path("TMessagesProj/src/main/java/org/telegram/ui/ActionBar/BottomSheet.java")
    s = p.read_text(encoding="utf-8")
    if "LiquidGlassGlobalHooks.applySheetAndImePhysics" in s:
        print(f"{GRN}✔ BottomSheet already patched{RST}"); return
    m = re.search(r"(private\s+void\s+startOpenAnimation\s*\(\s*\)\s*\{\s*\n)", s)
    if not m or "containerView" not in s:
        print(f"{YLW}⚠ BottomSheet: якорь startOpenAnimation/containerView не найден{RST}"); return
    s = add_import(s, "import com.exteragram.messenger.liquidglass.LiquidGlassGlobalHooks;")
    s = s.replace(m.group(1), m.group(1) + "        if (containerView != null) LiquidGlassGlobalHooks.applySheetAndImePhysics(containerView);\n", 1)
    p.write_text(s, encoding="utf-8")
    print(f"{GRN}✔ BottomSheet patched OK (пружинные шторки + IME){RST}")

def patch_actionbar_layout():
    p = Path("TMessagesProj/src/main/java/org/telegram/ui/ActionBar/ActionBarLayout.java")
    s = p.read_text(encoding="utf-8")
    if "LiquidGlassGlobalHooks.hookPageAnimator" in s:
        print(f"{GRN}✔ ActionBarLayout already patched{RST}"); return
    m = re.search(r"([ \t]*currentAnimation\.start\(\);\n)", s)
    if not m:
        print(f"{YLW}⚠ ActionBarLayout: якорь currentAnimation.start() не найден{RST}"); return
    s = add_import(s, "import com.exteragram.messenger.liquidglass.LiquidGlassGlobalHooks;")
    s = s.replace(m.group(1), "        LiquidGlassGlobalHooks.hookPageAnimator(currentAnimation, 240L);\n" + m.group(1))
    p.write_text(s, encoding="utf-8")
    print(f"{GRN}✔ ActionBarLayout patched OK (iOS-анимации переходов){RST}")

def patch_switch():
    p = Path("TMessagesProj/src/main/java/org/telegram/ui/Components/Switch.java")
    s = p.read_text(encoding="utf-8")
    if "LiquidGlassGlobalHooks.performSwitchHaptic" in s:
        print(f"{GRN}✔ Switch already patched{RST}"); return
    m = re.search(r"(public\s+void\s+setChecked\s*\(\s*boolean\s+checked\s*,\s*boolean\s+animated\s*\)\s*\{\s*\n)", s)
    if not m:
        print(f"{YLW}⚠ Switch: сигнатура setChecked(boolean, boolean) не совпала{RST}"); return
    s = add_import(s, "import com.exteragram.messenger.liquidglass.LiquidGlassGlobalHooks;")
    s = s.replace(m.group(1), m.group(1) + "        if (animated && checked != isChecked) LiquidGlassGlobalHooks.performSwitchHaptic(this);\n", 1)
    p.write_text(s, encoding="utf-8")
    print(f"{GRN}✔ Switch patched OK (глобальный хаптик тумблеров){RST}")

patch_base_fragment()
patch_dialogs()
patch_bottom_sheet()
patch_actionbar_layout()
patch_switch()
