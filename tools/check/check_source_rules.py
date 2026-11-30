#!/usr/bin/env python3
"""源码规则检查。编译器管不到的几条，逐个文件查（注释和字符串里的不算）：

1. forge/、mc112/、mixin/ 和主类之外，不许出现 Forge 的 @SubscribeEvent、@SideOnly、MinecraftForge.EVENT_BUS：
   业务代码订阅自带总线（bus/），端的区分靠客户端包和客户端入口。
2. 物品的 tag（getTagCompound、setTagCompound、getSubCompound 这一类）只许 KuvaItemData、KuvaStackIO 碰，
   别处一律走这两个类；按方法名查，NBTTagCompound 自己的读写不受影响。forge/、mc112/ 不查。
3. KuvaItemData.readRaw 只许在它上方登记表里写的「文件 方法」里调。
4. 不许 addItemStackToInventory、inventory.add(、ItemHandlerHelper.giveItemToPlayer：前两个在创造模式放不下时
   把剩下的清零，后一个把传进去的对象本身塞进背包。给玩家东西走 InventoryUtil.giveOrDrop。全树都查。
5. 模组卡的类型字段（kuvalich_modules 里的 "type"）只许 AbstractModule.setType 写：老卡靠这一处写格式戳认出来。
6. WeaponModuleHandler.getModules 只许在它上方登记表里写的「文件 方法」里调：读出的卡和武器 NBT 里的是同一个对象，
   新调用点要先确认只读、再登记。

用法：python tools/check/check_source_rules.py [仓库根目录]，有问题时逐行列出、退出码 1。
"""
import os
import re
import sys

PKG = "src/main/java/pers/roinflam/kuvalich"

SHELL_DIRS = ("forge/", "mc112/", "mixin/")
SHELL_FILES = {"KuvaLich.java", "event/BookGiveHandler.java"}
TAG_FREE_DIRS = ("forge/", "mc112/")
ITEM_DATA_FILES = {"utils/KuvaItemData.java", "utils/KuvaStackIO.java"}
TYPE_WRITER = ("base/item/AbstractModule.java", "setType")

STRIPPER = re.compile(r'/\*.*?\*/|//[^\n]*|"(?:\\.|[^"\\\n])*"|\'(?:\\.|[^\'\\\n])*\'', re.S)

FORGE_SUBSCRIBE = re.compile(r"\bnet\.minecraftforge\.fml\.common\.eventhandler\.(?:SubscribeEvent|\*)")
SUBSCRIBE_ANNOTATION = re.compile(r"@\s*SubscribeEvent\b")
BUS_SUBSCRIBE_IMPORT = re.compile(r"\bimport\s+pers\.roinflam\.kuvalich\.bus\.(?:SubscribeEvent|\*)\s*;")
SIDE_ONLY = re.compile(r"@\s*(?:[\w.]+\.)?SideOnly\b|\bnet\.minecraftforge\.fml\.relauncher\.SideOnly\b")
EVENT_BUS = re.compile(r"\bMinecraftForge\s*\.\s*EVENT_BUS\b")

ITEM_TAG_CALL = re.compile(
    r"(?:\.|::)\s*(getTagCompound|setTagCompound|hasTagCompound|getSubCompound|getOrCreateSubCompound|"
    r"removeSubCompound|setTagInfo|getOrCreateTag|hasTag|getTagElement|getOrCreateTagElement|removeTagKey|"
    r"addTagElement)\b")
READ_RAW_CALL = re.compile(r"\bKuvaItemData\s*(?:\.|::)\s*readRaw\b|(?<![\w.:])readRaw\s*\(")
READ_RAW_TABLE = re.compile(r"readRaw 登记表.*?\*/", re.S)
READ_RAW_ROW = re.compile(r"^\s*\*\s+([\w/]+\.java)\s+(\w+)", re.M)
MODULES_HOME = "module/weapon/WeaponModuleHandler.java"
MODULES_CALL = re.compile(r"\bWeaponModuleHandler\s*(?:\.|::)\s*getModules\b")
# 后面跟着参数表和 { 的是方法声明本身
MODULES_LOCAL_CALL = re.compile(r"(?<![\w.:])getModules\s*\((?![^;{}()]*\)\s*\{)")
MODULES_TABLE = re.compile(r"getModules 登记表.*?\*/", re.S)

BANNED_CALLS = [
    (re.compile(r"\baddItemStackToInventory\b"), "addItemStackToInventory"),
    (re.compile(r"(?:\binventory|\bgetInventory\s*\(\s*\))\s*\.\s*add\s*\("), "inventory.add("),
    (re.compile(r"\bItemHandlerHelper\s*\.\s*giveItemToPlayer\b"), "ItemHandlerHelper.giveItemToPlayer"),
]

TYPE_WRITE = re.compile(r"\b(?:set|put)\w*\s*\(\s*(?:[^,;(){}]*,\s*){0,2}\"type\"\s*,")

METHOD_HEAD = re.compile(r"(?:[\w$>\]]\s+)(\w+)\s*\([^;{}]*\)\s*(?:throws\s+[\w.,\s]+)?\{")
NOT_METHODS = {"if", "for", "while", "switch", "catch", "synchronized", "return", "new", "else", "try"}


def blank(match):
    return re.sub(r"[^\n]", " ", match.group(0))


def blank_except_type(match):
    # 查类型字段时字符串里只留 "type" 这一个字面量
    return match.group(0) if match.group(0) == '"type"' else blank(match)


def strip(text, keep_type=False):
    return STRIPPER.sub(blank_except_type if keep_type else blank, text)


def line_of(text, index):
    return text.count("\n", 0, index) + 1


def enclosing_method(code, index):
    name = None
    for m in METHOD_HEAD.finditer(code, 0, index):
        if m.group(1) not in NOT_METHODS:
            name = m.group(1)
    return name


def table_rows(src_root, rel, table_pattern):
    path = os.path.join(src_root, *rel.split("/"))
    allowed = set()
    if os.path.isfile(path):
        with open(path, encoding="utf-8") as f:
            table = table_pattern.search(f.read())
        if table:
            allowed = {f"{file} {method}" for file, method in READ_RAW_ROW.findall(table.group(0))}
    return allowed


def check_file(rel, raw, allowed, modules_allowed, problems):
    code = strip(raw)
    in_shell = rel.startswith(SHELL_DIRS) or rel in SHELL_FILES

    if not in_shell:
        for m in FORGE_SUBSCRIBE.finditer(code):
            problems.append(f"{rel}:{line_of(code, m.start())}: 业务代码不用 Forge 的订阅，改订阅自带总线：{m.group(0)}")
        # 只导入了 Forge 通配包、没导入自带总线注解时，@SubscribeEvent 指的是 Forge 的
        if (re.search(r"\bnet\.minecraftforge\.fml\.common\.eventhandler\.\*", code)
                and not BUS_SUBSCRIBE_IMPORT.search(code)):
            for m in SUBSCRIBE_ANNOTATION.finditer(code):
                problems.append(f"{rel}:{line_of(code, m.start())}: 业务代码不用 Forge 的 @SubscribeEvent")
        for m in SIDE_ONLY.finditer(code):
            problems.append(f"{rel}:{line_of(code, m.start())}: 不用 @SideOnly，客户端代码放客户端包、只从客户端入口加载")
        for m in EVENT_BUS.finditer(code):
            problems.append(f"{rel}:{line_of(code, m.start())}: 业务代码不碰 MinecraftForge.EVENT_BUS，订阅和发事件走自带总线或 platform/ 接口")

    if not rel.startswith(TAG_FREE_DIRS) and rel not in ITEM_DATA_FILES:
        for m in ITEM_TAG_CALL.finditer(code):
            problems.append(f"{rel}:{line_of(code, m.start())}: 物品的 tag 只许 KuvaItemData / KuvaStackIO 碰，改用它们的方法：{m.group(1)}")
        for m in READ_RAW_CALL.finditer(code):
            method = enclosing_method(code, m.start())
            if f"{rel} {method}" in allowed:
                continue
            problems.append(f"{rel}:{line_of(code, m.start())}: readRaw 只许登记过的调用点用（{method or '?'} 不在 KuvaItemData.readRaw 上方的登记表里）")

    calls = list(MODULES_CALL.finditer(code))
    if rel == MODULES_HOME:
        calls += [m for m in MODULES_LOCAL_CALL.finditer(code) if enclosing_method(code, m.start()) != "getModules"]
    for m in calls:
        method = enclosing_method(code, m.start())
        if f"{rel} {method}" not in modules_allowed:
            problems.append(f"{rel}:{line_of(code, m.start())}: WeaponModuleHandler.getModules 读出的卡和武器共用 NBT，"
                            f"只读的调用点登记进它上方的登记表（{method or '?'} 不在表里）")

    for pattern, name in BANNED_CALLS:
        for m in pattern.finditer(code):
            problems.append(f"{rel}:{line_of(code, m.start())}: 不许用 {name}（会吞物品），给玩家东西走 InventoryUtil.giveOrDrop")

    typed = strip(raw, keep_type=True)
    for m in TYPE_WRITE.finditer(typed):
        if (rel, enclosing_method(typed, m.start())) == TYPE_WRITER:
            continue
        problems.append(f"{rel}:{line_of(typed, m.start())}: 模组卡的类型字段只许 AbstractModule.setType 写")


def main():
    root = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
    src_root = os.path.normpath(os.path.join(root, PKG))
    if not os.path.isdir(src_root):
        print(f"找不到源码目录：{src_root}", file=sys.stderr)
        return 2
    allowed = table_rows(src_root, "utils/KuvaItemData.java", READ_RAW_TABLE)
    modules_allowed = table_rows(src_root, MODULES_HOME, MODULES_TABLE)
    problems = []
    for dirpath, _, files in os.walk(src_root):
        for name in files:
            if not name.endswith(".java"):
                continue
            path = os.path.join(dirpath, name)
            rel = os.path.relpath(path, src_root).replace(os.sep, "/")
            with open(path, encoding="utf-8") as f:
                check_file(rel, f.read(), allowed, modules_allowed, problems)
    for p in sorted(problems):
        print(p)
    if problems:
        print(f"源码规则检查没过，共 {len(problems)} 处（规则写在 tools/check/check_source_rules.py 开头）", file=sys.stderr)
        return 1
    print("源码规则检查通过")
    return 0


if __name__ == "__main__":
    sys.exit(main())
