# -*- coding: utf-8 -*-
"""生成《基于 Spring Boot 的宠物医院系统的设计与实现》Word 文档。"""
import os
from datetime import date

from docx import Document
from docx.enum.section import WD_SECTION
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_BREAK
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm, Pt, RGBColor

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
DOCS = os.path.join(ROOT, "docs")
SHOTS = os.path.join(DOCS, "screenshots")
FIGS = os.path.join(DOCS, "figures")
OUT = os.path.join(DOCS, "基于SpringBoot的宠物医院系统_设计与实现.docx")

INK = RGBColor(0x0F, 0x17, 0x2A)
MUTED = RGBColor(0x6B, 0x7A, 0x86)
TEAL = "0D9488"


# ------------------------------------------------------------------ 基础样式
def set_run_font(run, size=10.5, bold=False, color=INK, ascii_font="Times New Roman", ea="宋体"):
    run.font.size = Pt(size)
    run.font.bold = bold
    run.font.color.rgb = color
    run.font.name = ascii_font
    run._element.rPr.rFonts.set(qn("w:eastAsia"), ea)


def shade(cell, color):
    tcPr = cell._tc.get_or_add_tcPr()
    shd = OxmlElement("w:shd")
    shd.set(qn("w:val"), "clear")
    shd.set(qn("w:color"), "auto")
    shd.set(qn("w:fill"), color)
    tcPr.append(shd)


def field(paragraph, code):
    run = paragraph.add_run()
    fld_begin = OxmlElement("w:fldChar")
    fld_begin.set(qn("w:fldCharType"), "begin")
    instr = OxmlElement("w:instrText")
    instr.set(qn("xml:space"), "preserve")
    instr.text = code
    fld_sep = OxmlElement("w:fldChar")
    fld_sep.set(qn("w:fldCharType"), "separate")
    fld_end = OxmlElement("w:fldChar")
    fld_end.set(qn("w:fldCharType"), "end")
    run._r.append(fld_begin)
    run._r.append(instr)
    run._r.append(fld_sep)
    run._r.append(fld_end)


class Report:
    def __init__(self):
        self.doc = Document()
        self.chapter = 0
        self.fig = 0
        self.tab = 0
        self._setup_page()
        self._setup_styles()
        self._setup_header_footer()
        # 打开文档时自动更新目录域
        settings = self.doc.settings.element
        update = OxmlElement("w:updateFields")
        update.set(qn("w:val"), "true")
        settings.append(update)

    # ---------------- 页面与样式 ----------------
    def _setup_page(self):
        section = self.doc.sections[0]
        section.page_width = Cm(21)
        section.page_height = Cm(29.7)
        section.top_margin = Cm(2.5)
        section.bottom_margin = Cm(2.3)
        section.left_margin = Cm(2.6)
        section.right_margin = Cm(2.4)
        section.header_distance = Cm(1.3)
        section.footer_distance = Cm(1.2)

    def _setup_styles(self):
        normal = self.doc.styles["Normal"]
        normal.font.name = "Times New Roman"
        normal.font.size = Pt(10.5)
        normal.element.rPr.rFonts.set(qn("w:eastAsia"), "宋体")
        normal.paragraph_format.line_spacing = 1.5
        normal.paragraph_format.space_after = Pt(0)

    def _setup_header_footer(self):
        section = self.doc.sections[0]
        section.different_first_page_header_footer = True
        header = section.header.paragraphs[0]
        header.alignment = WD_ALIGN_PARAGRAPH.CENTER
        run = header.add_run("基于 Spring Boot 的宠物医院系统的设计与实现")
        set_run_font(run, 8.5, color=MUTED)

        footer = section.footer.paragraphs[0]
        footer.alignment = WD_ALIGN_PARAGRAPH.CENTER
        run = footer.add_run("— ")
        set_run_font(run, 9, color=MUTED)
        field(footer, "PAGE")
        run2 = footer.add_run(" —")
        set_run_font(run2, 9, color=MUTED)

    # ---------------- 文本 ----------------
    def p(self, text, indent=True, size=10.5, bold=False, align=None, space_after=4, color=INK, ea="宋体"):
        paragraph = self.doc.add_paragraph()
        paragraph.paragraph_format.line_spacing = 1.5
        paragraph.paragraph_format.space_after = Pt(space_after)
        if indent:
            paragraph.paragraph_format.first_line_indent = Pt(size * 2)
        if align is not None:
            paragraph.alignment = align
        else:
            paragraph.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
        run = paragraph.add_run(text)
        set_run_font(run, size, bold, color, ea=ea)
        return paragraph

    def h1(self, text, page_break=True):
        if page_break:
            self.doc.add_page_break()
        self.chapter += 1
        self.fig = 0
        self.tab = 0
        paragraph = self.doc.add_paragraph()
        paragraph.paragraph_format.space_before = Pt(6)
        paragraph.paragraph_format.space_after = Pt(12)
        paragraph.paragraph_format.keep_with_next = True
        run = paragraph.add_run(f"{self.chapter}  {text}")
        set_run_font(run, 16, True, INK, ea="黑体")
        # 章节标题下加一条细线
        pPr = paragraph._p.get_or_add_pPr()
        borders = OxmlElement("w:pBdr")
        bottom = OxmlElement("w:bottom")
        bottom.set(qn("w:val"), "single")
        bottom.set(qn("w:sz"), "6")
        bottom.set(qn("w:space"), "4")
        bottom.set(qn("w:color"), TEAL)
        borders.append(bottom)
        pPr.append(borders)
        return paragraph

    def h2(self, text):
        paragraph = self.doc.add_paragraph()
        paragraph.paragraph_format.space_before = Pt(14)
        paragraph.paragraph_format.space_after = Pt(6)
        paragraph.paragraph_format.keep_with_next = True
        run = paragraph.add_run(text)
        set_run_font(run, 13, True, INK, ea="黑体")
        return paragraph

    def h3(self, text):
        paragraph = self.doc.add_paragraph()
        paragraph.paragraph_format.space_before = Pt(10)
        paragraph.paragraph_format.space_after = Pt(4)
        paragraph.paragraph_format.keep_with_next = True
        run = paragraph.add_run(text)
        set_run_font(run, 11.5, True, RGBColor(0x0B, 0x5B, 0x53), ea="黑体")
        return paragraph

    def bullets(self, items, indent=0.6):
        for item in items:
            paragraph = self.doc.add_paragraph()
            paragraph.paragraph_format.left_indent = Cm(indent)
            paragraph.paragraph_format.first_line_indent = Cm(-0.45)
            paragraph.paragraph_format.line_spacing = 1.5
            paragraph.paragraph_format.space_after = Pt(2)
            run = paragraph.add_run("· " + item)
            set_run_font(run, 10.5)

    def code(self, text):
        for line in text.strip("\n").split("\n"):
            paragraph = self.doc.add_paragraph()
            paragraph.paragraph_format.left_indent = Cm(0.5)
            paragraph.paragraph_format.line_spacing = 1.15
            paragraph.paragraph_format.space_after = Pt(0)
            shading = OxmlElement("w:shd")
            shading.set(qn("w:val"), "clear")
            shading.set(qn("w:fill"), "F4F7F8")
            paragraph._p.get_or_add_pPr().append(shading)
            run = paragraph.add_run(line if line else " ")
            set_run_font(run, 9, ascii_font="Consolas", ea="微软雅黑")
        self.doc.add_paragraph().paragraph_format.space_after = Pt(0)

    def caption(self, text, before=3, after=10):
        paragraph = self.doc.add_paragraph()
        paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
        paragraph.paragraph_format.space_before = Pt(before)
        paragraph.paragraph_format.space_after = Pt(after)
        run = paragraph.add_run(text)
        set_run_font(run, 9, False, MUTED)

    def figure(self, filename, caption, width=15.2):
        path = os.path.join("figures", filename) if not os.path.isabs(filename) else filename
        paragraph = self.doc.add_paragraph()
        paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
        paragraph.paragraph_format.space_before = Pt(8)
        paragraph.paragraph_format.space_after = Pt(2)
        paragraph.add_run().add_picture(os.path.join(DOCS, path), width=Cm(width))
        self.fig += 1
        self.caption(f"图 {self.chapter}-{self.fig}  {caption}")

    def shot(self, filename, caption, width=7.4):
        path = os.path.join(SHOTS, filename)
        paragraph = self.doc.add_paragraph()
        paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
        paragraph.paragraph_format.space_before = Pt(2)
        paragraph.paragraph_format.space_after = Pt(2)
        paragraph.add_run().add_picture(path, width=Cm(width))
        self.fig += 1
        self.caption(f"图 {self.chapter}-{self.fig}  {caption}", before=1, after=6)

    def shot_grid(self, items, cols=2, cell_width=8.0):
        """两列截图网格：每项 (文件名, 图注, 宽度cm)。"""
        table = self.doc.add_table(rows=0, cols=cols)
        table.alignment = WD_TABLE_ALIGNMENT.CENTER
        try:
            table.style = "Table Normal"
        except KeyError:
            pass
        borders = OxmlElement("w:tblBorders")
        for edge in ("top", "left", "bottom", "right", "insideH", "insideV"):
            el = OxmlElement(f"w:{edge}")
            el.set(qn("w:val"), "nil")
            borders.append(el)
        table._tbl.tblPr.append(borders)
        for start in range(0, len(items), cols):
            cells = table.add_row().cells
            for i in range(cols):
                cells[i].width = Cm(cell_width)
                if start + i >= len(items):
                    continue
                filename, caption, width = items[start + i]
                paragraph = cells[i].paragraphs[0]
                paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
                paragraph.paragraph_format.space_before = Pt(4)
                paragraph.paragraph_format.space_after = Pt(2)
                paragraph.add_run().add_picture(os.path.join(SHOTS, filename), width=Cm(width))
                self.fig += 1
                cap = cells[i].add_paragraph()
                cap.alignment = WD_ALIGN_PARAGRAPH.CENTER
                cap.paragraph_format.space_after = Pt(8)
                run = cap.add_run(f"图 {self.chapter}-{self.fig}  {caption}")
                set_run_font(run, 8.5, False, MUTED)
        self.doc.add_paragraph().paragraph_format.space_after = Pt(2)

    def table(self, headers, rows, caption=None, widths=None, font_size=8.5, header_fill=TEAL):
        if caption:
            self.tab += 1
            paragraph = self.doc.add_paragraph()
            paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
            paragraph.paragraph_format.space_before = Pt(8)
            paragraph.paragraph_format.space_after = Pt(3)
            run = paragraph.add_run(f"表 {self.chapter}-{self.tab}  {caption}")
            set_run_font(run, 9, False, MUTED)

        table = self.doc.add_table(rows=1, cols=len(headers))
        table.style = "Table Grid"
        table.alignment = WD_TABLE_ALIGNMENT.CENTER
        table.autofit = True
        if widths:
            for i, width in enumerate(widths):
                table.columns[i].width = Cm(width)

        header_cells = table.rows[0].cells
        for i, text in enumerate(headers):
            shade(header_cells[i], header_fill)
            paragraph = header_cells[i].paragraphs[0]
            paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
            paragraph.paragraph_format.space_after = Pt(1)
            run = paragraph.add_run(str(text))
            set_run_font(run, font_size, True, RGBColor(0xFF, 0xFF, 0xFF), ea="微软雅黑")

        for row in rows:
            cells = table.add_row().cells
            for i, value in enumerate(row):
                paragraph = cells[i].paragraphs[0]
                paragraph.paragraph_format.space_after = Pt(1)
                paragraph.paragraph_format.line_spacing = 1.15
                if i == 0:
                    paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
                run = paragraph.add_run(str(value))
                set_run_font(run, font_size, ea="微软雅黑")

        # repeat header row on page break
        trPr = table.rows[0]._tr.get_or_add_trPr()
        tblHeader = OxmlElement("w:tblHeader")
        tblHeader.set(qn("w:val"), "true")
        trPr.append(tblHeader)

        self.doc.add_paragraph().paragraph_format.space_after = Pt(2)
        return table

    def toc(self):
        self.doc.add_page_break()
        paragraph = self.doc.add_paragraph()
        paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
        run = paragraph.add_run("目  录")
        set_run_font(run, 18, True, INK, ea="黑体")
        paragraph.paragraph_format.space_after = Pt(16)

        paragraph = self.doc.add_paragraph()
        field(paragraph, 'TOC \\o "1-2" \\h \\z \\u')
        note = self.doc.add_paragraph()
        note.alignment = WD_ALIGN_PARAGRAPH.CENTER
        run = note.add_run("（在 Word 中按 Ctrl+A 后 F9，或右键“更新域”，可生成带页码的目录）")
        set_run_font(run, 8.5, False, MUTED)

    # ---------------- 封面 ----------------
    def cover(self):
        for _ in range(3):
            self.doc.add_paragraph()
        paragraph = self.doc.add_paragraph()
        paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
        run = paragraph.add_run("课 程 设 计 报 告")
        set_run_font(run, 16, True, MUTED, ea="黑体")

        self.doc.add_paragraph()
        paragraph = self.doc.add_paragraph()
        paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
        run = paragraph.add_run("基于 Spring Boot 的\n宠物医院系统的设计与实现")
        run.font.size = Pt(28)
        run.font.bold = True
        run.font.color.rgb = INK
        run.font.name = "Times New Roman"
        run._element.rPr.rFonts.set(qn("w:eastAsia"), "黑体")
        paragraph.paragraph_format.line_spacing = 1.35

        paragraph = self.doc.add_paragraph()
        paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
        paragraph.paragraph_format.space_before = Pt(10)
        run = paragraph.add_run("—— 宠康 PawCare 三端一体管理系统")
        set_run_font(run, 14, False, RGBColor(0x0B, 0x7C, 0x72), ea="微软雅黑")

        for _ in range(4):
            self.doc.add_paragraph()

        info = [
            ("课程名称", "软件工程课程设计"),
            ("专业班级", "____________________________"),
            ("学生姓名", "____________________________"),
            ("学　　号", "____________________________"),
            ("指导教师", "____________________________"),
        ]
        table = self.doc.add_table(rows=0, cols=2)
        table.alignment = WD_TABLE_ALIGNMENT.CENTER
        for label, value in info:
            cells = table.add_row().cells
            cells[0].width = Cm(3.6)
            cells[1].width = Cm(9.0)
            p1 = cells[0].paragraphs[0]
            p1.alignment = WD_ALIGN_PARAGRAPH.RIGHT
            r1 = p1.add_run(label)
            set_run_font(r1, 12, False, MUTED, ea="微软雅黑")
            p2 = cells[1].paragraphs[0]
            p2.paragraph_format.left_indent = Cm(0.6)
            r2 = p2.add_run(value)
            set_run_font(r2, 12, False, INK, ea="微软雅黑")
            for cell in cells:
                tcPr = cell._tc.get_or_add_tcPr()
                borders = OxmlElement("w:tcBorders")
                for border in ["top", "left", "bottom", "right"]:
                    edge = OxmlElement(f"w:{border}")
                    edge.set(qn("w:val"), "nil")
                    borders.append(edge)
                tcPr.append(borders)

        for _ in range(5):
            self.doc.add_paragraph()
        paragraph = self.doc.add_paragraph()
        paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
        run = paragraph.add_run("2026 年 11 月")
        set_run_font(run, 12, False, MUTED, ea="微软雅黑")


# ------------------------------------------------------------------ 正文
def build():
    report = Report()
    doc = report.doc

    report.cover()
    report.doc.add_page_break()

    # 摘要
    paragraph = doc.add_paragraph()
    paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = paragraph.add_run("摘  要")
    set_run_font(run, 16, True, INK, ea="黑体")
    paragraph.paragraph_format.space_after = Pt(12)

    report.p("随着城市养宠家庭数量持续增长，宠物医院的接诊量、病历与药品管理压力迅速上升。传统以纸质登记和"
             "电子表格为主的管理方式存在号源分配不均、病历难以追溯、药品库存与处方脱节、账单容易漏收等问题。"
             "本文设计并实现了基于 Spring Boot 的宠物医院管理系统 PawCare（宠康），面向宠物主人、医生与管理员"
             "三类角色，覆盖宠物档案、预约挂号、电子病历、处方与药品库存、账单支付、消息通知和经营看板等业务。")
    report.p("系统采用前后端分离思路：后端基于 Spring Boot 3.5、Spring Data JPA、Spring Security 与 JWT，"
             "提供 REST API 和 WebSocket 实时通知；前端为零构建的原生 ES Module 单页应用，三端共用一套静态资源。"
             "针对预约抢号、处方扣库存、重复支付等并发场景，系统使用数据库条件更新与本地事务保证一致性，并配合"
             "状态机、数据归属校验和统一异常处理。测试结果表明，系统主链路完整、边界处理正确，能够满足课程设计"
             "与小型宠物医院日常业务的需求。")
    paragraph = doc.add_paragraph()
    paragraph.paragraph_format.space_before = Pt(10)
    run = paragraph.add_run("关键词：")
    set_run_font(run, 10.5, True)
    run2 = paragraph.add_run("Spring Boot；宠物医院；预约挂号；电子病历；JWT；WebSocket")
    set_run_font(run2, 10.5)

    report.toc()

    # ---------------- 第 1 章 ----------------
    report.h1("绪论", page_break=True)
    report.h2("1.1  项目背景")
    report.p("《中国宠物行业白皮书》的统计显示，城镇犬猫数量已超过一亿只，宠物医疗是继宠物食品之后的第二大细分市场。"
             "与业务量快速增长不相匹配的是，大量中小型宠物医院仍在使用纸质病历本、微信群预约和手工记账：号源靠电话"
             "口头确认，容易出现重复预约；病历散落在不同医生手中，复诊时难以追溯；药品出入库与处方脱节，库存预警滞后；"
             "诊疗费用依赖前台人工核对，漏收、错收时有发生。")
    report.p("另一方面，宠物主人对就医体验的期望明显提高：希望能够在线查看医生排班、随时预约、看到宠物的历史病历与"
             "用药记录，并能在线完成支付。医院管理者则需要从预约量、收入、库存等维度掌握经营状况。这些需求无法依靠"
             "单机软件或电子表格满足，需要一个多角色、可联网、数据一致的业务系统。")
    report.p("Spring Boot 提供了开箱即用的 Web 容器、依赖注入、数据访问与安全框架，配合 JPA 可以在较短时间内搭建"
             "结构清晰、易于部署的后端服务，非常适合课程设计这类周期短、功能相对完整的项目。因此本文选择以 Spring Boot "
             "为核心，设计并实现一套面向宠物医院的三端一体管理系统。")

    report.h2("1.2  建设目标")
    report.bullets([
        "业务闭环：打通“建档—预约—签到—接诊—开方—扣库存—出账—支付—消息通知”的完整链路，每一环都可演示、可追溯。",
        "三端协同：宠物主人端、医生工作台、管理后台共用一套后端与静态资源，按角色进入不同工作区。",
        "数据一致：预约号源、药品库存、账单状态在并发场景下不超卖、不超扣、不重复支付。",
        "开箱即用：默认使用 H2 文件数据库，一条命令启动；同时提供 MySQL、Docker 与 Nginx 部署方案。",
        "可交付：配套设计文档、接口说明、建表脚本、自动化测试与界面截图，满足课程验收要求。",
    ])

    report.h2("1.3  国内外现状")
    report.p("国外宠物医院信息化起步较早，Vetstar、ezyVet、Cornerstone 等产品已经形成较完整的诊疗、影像、库存与"
             "客户管理体系；国内也出现了面向连锁宠物医院的小程序与 SaaS 平台，通常以预约挂号和会员营销为切入点。"
             "但这类商业系统价格较高、部署依赖厂商，不适合作为教学项目研究其内部实现。")
    report.p("在课程设计层面，常见的宠物医院项目多为单端 CRUD 练习：只实现宠物档案或预约登记，缺少医生接诊、处方与"
             "库存联动、账单支付等闭环，也较少考虑并发与权限。本文在完成三端功能的同时，重点补充了状态机、条件更新、"
             "数据归属校验和实时消息等工程化设计，使系统更接近真实业务。")

    report.h2("1.4  主要工作")
    report.p("本文的主要工作包括：第一，梳理宠物医院的角色、业务场景与关键规则，形成需求规格；第二，完成系统架构、"
             "模块、数据库与接口设计；第三，使用 Spring Boot + JPA + JWT + WebSocket 实现后端，使用零构建的"
             "原生 ES Module 实现三端前端；第四，针对预约、库存、支付等并发点设计一致性方案；第五，编写自动化测试、"
             "部署脚本与设计文档，并完成界面与链路的验收。")

    # ---------------- 第 2 章 ----------------
    report.h1("需求分析")
    report.h2("2.1  角色与权限")
    report.p("系统包含宠物主人、医生、管理员三类角色。三类角色共享同一套账号体系，登录后由 JWT 中的角色声明决定"
             "可访问的接口与页面。除角色外，系统还对“数据归属”做二次校验：主人只能操作自己的宠物与预约，医生只能"
             "处理分配给自己的预约。")
    report.table(
        ["角色", "使用者", "核心权限", "数据范围"],
        [
            ["宠物主人", "养宠家庭", "建立宠物档案、预约挂号、取消预约、查看病历与处方、支付账单、接收消息", "本人及本人宠物"],
            ["医生", "门诊医生", "查看今日候诊队列、签到、开始接诊、书写病历、开立处方、完成就诊", "分配给本人的预约"],
            ["管理员", "院长 / 前台", "科室与医生管理、排班生成、药品与库存、用户与公告、预约总览、经营看板", "全院数据"],
        ],
        caption="角色与权限",
        widths=[3.0, 3.2, 7.6, 3.6],
    )

    report.h2("2.2  核心业务流程")
    report.h3("2.2.1  预约挂号")
    report.p("主人在首页选择科室，查看该科室医生与未来 7 天排班，选择日期与上午/下午时段，再选择就诊宠物、填写主诉并"
             "提交。系统校验宠物归属、排班是否开放、是否超过 7 天、是否重复预约，然后以条件更新占用号源，生成预约号"
             "与取号，写入状态日志，并给医生和主人各发一条站内信。")
    report.h3("2.2.2  到院接诊")
    report.p("宠物到院后，医生在今日队列中点击“签到”，预约进入已签到状态；随后点击“开始接诊”，状态变为就诊中。"
             "医生填写主诉、体温、体重、诊断、治疗方案、医嘱与复诊日期，并通过药品检索添加处方明细。提交后系统在同一"
             "事务中写入病历、处方与明细、扣减药品库存、生成待支付账单，并把预约置为已完成。")
    report.h3("2.2.3  账单结算")
    report.p("主人在“我的账单”或预约详情中看到待支付账单，选择微信、支付宝、现金或银行卡完成支付。系统使用带状态"
             "条件的更新语句把账单从待支付改为已支付，重复提交会返回 409，避免重复扣款。")

    report.h2("2.3  功能需求")
    report.table(
        ["端", "模块", "功能点", "说明"],
        [
            ["主人端", "账号", "注册、登录、资料与密码", "注册即创建主人账号并自动登录"],
            ["主人端", "宠物档案", "新增、编辑、删除、列表", "记录品种、生日、体重、绝育、过敏史"],
            ["主人端", "预约挂号", "科室/医生/排班浏览、提交预约、取消", "号源实时显示，重复预约与满号被拦截"],
            ["主人端", "就诊记录", "预约列表、状态时间线、病历、处方", "按状态筛选，可查看诊断与用药"],
            ["主人端", "账单", "账单列表、费用明细、在线支付", "支持四种支付方式，防重复支付"],
            ["主人端", "消息", "站内信列表、未读数、已读", "预约与账单变化实时推送"],
            ["医生端", "工作台", "今日统计、候诊队列、叫号", "按取号顺序展示，支持签到与开始接诊"],
            ["医生端", "接诊", "病历书写、处方开立、完成就诊", "完成后自动生成账单并扣库存"],
            ["医生端", "排班", "未来排班与预约量", "只读展示，便于安排门诊"],
            ["管理端", "看板", "今日预约、收入、待支付、库存预警、7 日趋势", "图表与列表结合"],
            ["管理端", "预约管理", "全量预约查询、详情、取消", "支持按状态筛选"],
            ["管理端", "科室与医生", "增删改查、状态维护", "科室下有医生时禁止删除"],
            ["管理端", "排班", "按医生批量生成、停诊、删除", "有预约的时段不能删除"],
            ["管理端", "药品", "增删改查、入库、停用、低库存筛选", "开方时只能选择在用药品"],
            ["管理端", "用户", "账号列表、禁用/启用、重置密码", "管理员账号不可禁用"],
            ["管理端", "公告", "发布、编辑、下架、删除", "主人端首页展示已发布公告"],
        ],
        caption="功能需求清单",
        widths=[1.8, 2.4, 5.6, 7.0],
    )

    report.h2("2.4  非功能需求")
    report.table(
        ["类别", "指标", "说明"],
        [
            ["性能", "单机 100 并发内响应 < 500ms", "演示数据规模下，列表与详情接口均在百毫秒级"],
            ["一致性", "号源、库存、账单不超卖/超扣/重复", "条件更新 + 本地事务 + 唯一约束"],
            ["安全", "密码不可逆、接口需鉴权、越权可拦截", "BCrypt、JWT、角色与数据归属双重校验"],
            ["可用性", "首次启动即可演示", "H2 文件库自动建表并写入演示数据"],
            ["兼容性", "Chrome / Edge 最新版，移动端 480px", "响应式布局，主人端为移动优先"],
            ["可维护性", "分层清晰、统一响应与异常", "controller / service / repository 分层，统一 ApiResponse"],
        ],
        caption="非功能需求",
        widths=[2.4, 5.6, 8.8],
    )

    report.h2("2.5  典型用例")
    report.p("以“预约挂号”为例：主人在预约页选择内科、苏晓禾医生、明天上午，选择宠物“团子”，填写“连续两天呕吐”，"
             "点击确认。系统依次校验：宠物属于当前主人且状态正常；排班存在、开放且未过期；该宠物在该时段没有其他有效"
             "预约；号源未满。校验通过后条件更新排班已约数，生成预约号与取号，写入状态日志并发送消息。若号源已满，"
             "返回 409 并提示“该时段号源已满，请选择其他时段”。异常流程还包括：宠物不属于本人（403）、排班已停诊"
             "（400）、重复提交（409）。")

    # ---------------- 第 3 章 ----------------
    report.h1("总体设计")
    report.h2("3.1  技术选型")
    report.table(
        ["层次", "技术", "版本", "选型理由"],
        [
            ["后端框架", "Spring Boot", "3.5.15", "自动配置、内嵌 Tomcat，便于快速交付"],
            ["数据访问", "Spring Data JPA / Hibernate", "6.6", "实体映射清晰，支持派生查询与 JPQL"],
            ["安全", "Spring Security + JWT (jjwt)", "6.5 / 0.12.6", "无状态鉴权，适合前后端分离"],
            ["实时通信", "Spring WebSocket", "6.2", "原生协议，轻量，便于演示推送"],
            ["数据库", "H2 / MySQL", "2.3 / 8.0", "H2 开箱即用，MySQL 用于正式部署"],
            ["前端", "原生 ES Module + CSS", "—", "零构建、零依赖，降低运行门槛"],
            ["部署", "Docker Compose + Nginx", "—", "一键部署，支持 WebSocket 反向代理"],
        ],
        caption="技术选型",
        widths=[2.6, 5.6, 3.0, 5.6],
    )

    report.h2("3.2  系统架构")
    report.p("系统采用分层架构，自上而下分为用户层、接入层、业务层与数据层。用户层是三端页面；接入层负责安全过滤、"
             "REST 路由与 WebSocket 握手；业务层按领域拆分为账号、档案、预约、接诊、处方、账单、消息与统计八个模块；"
             "数据层通过 JPA 访问 H2 或 MySQL。各层之间只通过接口与 DTO 交互，不暴露实体对象。")
    report.figure("architecture.png", "系统总体架构", width=16.0)
    report.p("接入层中的安全过滤器会解析请求头中的 Bearer Token，校验签名与有效期，并把用户信息放入安全上下文；"
             "业务层通过标注了 @Transactional 的服务方法组织事务；数据层使用 JPA 的派生查询和少量 JPQL 完成统计与"
             "条件更新。WebSocket 连接在握手阶段同样校验 Token，连接建立后按用户与角色登记会话，消息统一由注册表推送。")

    report.h2("3.3  模块划分")
    report.table(
        ["模块", "主要职责", "关键类"],
        [
            ["认证与账号", "登录、注册、资料、改密、账号状态", "AuthController / AuthService / JwtService"],
            ["宠物档案", "宠物 CRUD 与归属校验", "PetController / PetService"],
            ["预约挂号", "排班查询、占号、取消、签到、开始接诊", "AppointmentController / AppointmentService"],
            ["接诊与病历", "病历写入、完成就诊、生成账单", "AppointmentService / MedicalRecord"],
            ["处方与库存", "药品检索、处方明细、条件扣减库存", "PrescriptionService（内聚于接诊事务）"],
            ["账单支付", "账单查询、支付、防重复", "BillController / BillService"],
            ["消息通知", "站内信、未读数、WebSocket 推送", "MessageService / WsSessionRegistry"],
            ["统计看板", "KPI、趋势、科室分布、库存预警", "AdminService / DashboardView"],
        ],
        caption="模块划分",
        widths=[2.8, 8.6, 6.2],
    )

    report.h2("3.4  工程结构")
    report.p("后端按“接口—服务—仓库—实体”分层组织，前端按“基础设施—路由—视图”组织，三端共用同一套静态资源。")
    report.code("""backend/src/main/java/com/pawcare/
├─ common/      统一响应、业务异常、全局异常、TraceId、事务后置动作
├─ config/      安全配置、WebSocket 配置、演示数据初始化
├─ domain/      14 个 JPA 实体与领域常量
├─ repository/  14 个 Spring Data 仓库（含条件更新与统计查询）
├─ security/    JWT 生成解析、认证过滤器、登录用户
├─ service/     认证、档案、目录、预约、账单、消息、后台
├─ web/         控制器与 DTO
└─ ws/          WebSocket 处理器、握手拦截器、会话注册表
frontend/
├─ index.html
├─ app.css      设计系统（移动优先 + 响应式）
└─ js/
   ├─ app.js    路由、三端骨架、未读数、WebSocket
   ├─ core.js   REST 客户端、格式化、弹窗、表单
   └─ views/    login / owner / vet / admin""")

    report.h2("3.5  关键设计决策")
    report.bullets([
        "前端零构建：不使用 npm 与打包工具，浏览器直接加载 ES Module，避免评委机器缺少 Node 环境导致无法演示；"
        "同时保留清晰的路由与视图分层，便于维护。",
        "条件更新而不是先查后改：占号、扣库存、支付都使用带状态条件的 UPDATE 语句，把并发控制下沉到数据库，"
        "避免“查询—判断—更新”之间的竞态。",
        "双数据库配置：默认 H2 文件数据库，首次启动自动建表并写入演示数据；生产环境通过 mysql profile 切换，"
        "同一套实体与仓库代码无需修改。",
        "统一响应与异常：所有接口返回 {code, message, data, traceId}，业务异常映射为明确的状态码与提示，"
        "前端只需处理一种结构。",
    ])

    # ---------------- 第 4 章 ----------------
    report.h1("数据库设计")
    report.h2("4.1  设计规范")
    report.bullets([
        "表名与字段名统一使用小写下划线，实体类使用驼峰并在 @Table/@Column 中显式声明。",
        "主键统一为自增 BIGINT；所有业务表包含 created_at、updated_at，便于审计与排序。",
        "金额使用 DECIMAL(10,2)，体温使用 DECIMAL(4,1)，体重使用 DECIMAL(6,2)，避免浮点误差。",
        "枚举使用短字符串（如 BOOKED、FINISHED），便于阅读与排查；状态流转单独记录日志表。",
        "账号、预约号、账单号、科室编码、医生账号等设置唯一约束，从数据库层兜底重复数据。",
    ])

    report.h2("4.2  实体关系")
    report.p("系统共 14 张表。主人（sys_user）与宠物、预约、账单、消息是一对多；科室与医生、医生与排班、排班与预约"
             "是一对多；预约与病历、处方、账单是一对一；处方与明细、明细与药品是一对多。预约状态变化写入"
             "appointment_log，用于时间线展示。")
    report.figure("er.png", "核心数据模型（ER 图）", width=16.0)

    report.h2("4.3  表清单")
    report.table(
        ["序号", "表名", "说明", "关键字段"],
        [
            ["1", "sys_user", "账号（主人/医生/管理员）", "username, password, role, status"],
            ["2", "pet", "宠物档案", "owner_id, name, species, weight_kg, allergy"],
            ["3", "department", "科室", "name, code, sort_no, status"],
            ["4", "vet", "医生档案", "user_id, dept_id, title, consult_fee"],
            ["5", "vet_schedule", "排班与号源", "vet_id, work_date, period, capacity, booked"],
            ["6", "appointment", "预约", "appt_no, owner_id, pet_id, vet_id, status, queue_no"],
            ["7", "appointment_log", "预约状态流转", "appointment_id, from_status, to_status"],
            ["8", "medical_record", "电子病历", "appointment_id, diagnosis, treatment, advice"],
            ["9", "prescription", "处方", "record_id, total_amount, status"],
            ["10", "prescription_item", "处方明细", "medicine_id, qty, dosage, days"],
            ["11", "medicine", "药品与库存", "name, price, stock, warn_stock"],
            ["12", "bill", "账单", "bill_no, total_amount, status, pay_method"],
            ["13", "message", "站内信", "user_id, type, is_read, biz_id"],
            ["14", "notice", "公告", "title, content, type, status"],
        ],
        caption="数据表清单",
        widths=[1.2, 3.6, 5.4, 7.2],
    )

    report.h2("4.4  关键表结构")
    report.table(
        ["字段", "类型", "约束", "说明"],
        [
            ["id", "BIGINT", "PK, AUTO_INCREMENT", "主键"],
            ["username", "VARCHAR(40)", "NOT NULL, UNIQUE", "登录账号"],
            ["password", "VARCHAR(100)", "NOT NULL", "BCrypt 密文"],
            ["nickname", "VARCHAR(40)", "NOT NULL", "显示名称"],
            ["phone", "VARCHAR(20)", "—", "联系电话"],
            ["role", "VARCHAR(16)", "NOT NULL", "OWNER / VET / ADMIN"],
            ["status", "INT", "NOT NULL", "1 正常，0 禁用"],
            ["created_at / updated_at", "DATETIME", "—", "创建与更新时间"],
        ],
        caption="sys_user 账号表",
        widths=[4.0, 4.2, 4.6, 4.6],
    )
    report.table(
        ["字段", "类型", "约束", "说明"],
        [
            ["id", "BIGINT", "PK", "主键"],
            ["appt_no", "VARCHAR(32)", "UNIQUE", "预约号"],
            ["owner_id / pet_id", "BIGINT", "NOT NULL, INDEX", "主人与宠物"],
            ["vet_id / dept_id / schedule_id", "BIGINT", "NOT NULL", "医生、科室、排班"],
            ["work_date / period", "DATE / VARCHAR(4)", "NOT NULL", "就诊日期与时段"],
            ["queue_no", "INT", "NOT NULL", "取号"],
            ["status", "VARCHAR(16)", "INDEX", "六种状态"],
            ["fee", "DECIMAL(10,2)", "—", "诊费（下单时快照）"],
            ["checked_in_at / started_at / finished_at", "DATETIME", "—", "关键时间点"],
            ["cancel_reason", "VARCHAR(200)", "—", "取消原因"],
        ],
        caption="appointment 预约表",
        widths=[4.6, 4.0, 4.2, 4.6],
    )
    report.table(
        ["字段", "类型", "约束", "说明"],
        [
            ["appointment_id", "BIGINT", "UNIQUE", "一次预约一份病历"],
            ["chief_complaint", "VARCHAR(500)", "—", "主诉"],
            ["temperature / weight_kg", "DECIMAL", "—", "体温、体重"],
            ["diagnosis", "VARCHAR(500)", "NOT NULL", "诊断结论"],
            ["treatment / advice", "VARCHAR(500)", "—", "治疗方案与医嘱"],
            ["follow_up_date", "DATE", "—", "复诊日期"],
        ],
        caption="medical_record 病历表",
        widths=[4.2, 4.0, 3.4, 5.8],
    )
    report.table(
        ["字段", "类型", "约束", "说明"],
        [
            ["prescription_id", "BIGINT", "INDEX", "所属处方"],
            ["medicine_id / medicine_name", "BIGINT / VARCHAR(60)", "NOT NULL", "药品快照"],
            ["qty / unit_price / amount", "INT / DECIMAL(10,2)", "NOT NULL", "数量、单价、小计"],
            ["dosage / days", "VARCHAR(100) / INT", "—", "用法用量与天数"],
        ],
        caption="prescription_item 处方明细",
        widths=[4.6, 5.6, 3.4, 3.8],
    )
    report.table(
        ["字段", "类型", "约束", "说明"],
        [
            ["bill_no", "VARCHAR(32)", "UNIQUE", "账单号"],
            ["appointment_id", "BIGINT", "UNIQUE", "一次就诊一张账单"],
            ["consult_fee / medicine_fee / other_fee", "DECIMAL(10,2)", "NOT NULL", "费用构成"],
            ["total_amount", "DECIMAL(10,2)", "NOT NULL", "合计"],
            ["status / pay_method", "VARCHAR(16)", "INDEX", "待支付 / 已支付 / 已退款"],
            ["paid_at", "DATETIME", "—", "支付时间"],
        ],
        caption="bill 账单表",
        widths=[5.2, 4.6, 3.2, 4.4],
    )

    report.h2("4.5  索引与唯一约束")
    report.table(
        ["对象", "类型", "字段", "目的"],
        [
            ["uk_user_username", "唯一", "username", "账号不重复"],
            ["uk_appt_no / uk_bill_no", "唯一", "appt_no / bill_no", "业务单号不重复"],
            ["uk_schedule_slot", "唯一", "vet_id, work_date, period", "同一医生同一时段只有一条排班"],
            ["uk_record_appt", "唯一", "appointment_id", "一次预约只允许一份病历"],
            ["uk_bill_appt", "唯一", "appointment_id", "一次就诊只生成一张账单"],
            ["idx_appt_owner", "普通", "owner_id", "主人预约列表"],
            ["idx_appt_vet_date", "普通", "vet_id, work_date", "医生今日队列"],
            ["idx_appt_status", "普通", "status", "状态筛选与统计"],
            ["idx_msg_user", "普通", "user_id", "站内信列表与未读数"],
        ],
        caption="主要索引与约束",
        widths=[4.4, 2.2, 6.0, 4.6],
    )

    report.h2("4.6  并发与一致性设计")
    report.p("预约、扣库存、支付是三个典型的并发点。系统没有采用“先查询再修改”的写法，而是把判断条件写进 UPDATE 语句，"
             "由数据库保证原子性。以占号为例：")
    report.code("""@Modifying
@Query("update Schedule s set s.booked = s.booked + 1 " +
       "where s.id = :id and s.booked < s.capacity and s.status = 1")
int reserve(@Param("id") Long id);

int updated = scheduleRepository.reserve(scheduleId);
if (updated == 0) {
    throw BizException.conflict(40901, "该时段号源已满，请选择其他时段");
}""")
    report.p("库存扣减同样使用 stock >= qty 作为条件，任何一条明细扣减失败都会抛出业务异常，整个接诊事务回滚，"
             "不会出现“扣了一半”的脏数据。账单支付使用 status = 'UNPAID' 作为条件，重复支付时影响行数为 0，"
             "接口返回 409。")

    # ---------------- 第 5 章 ----------------
    report.h1("接口设计")
    report.h2("5.1  REST 规范")
    report.bullets([
        "所有业务接口以 /api 为前缀，资源使用复数名词，动作用 POST 子路径表达（如 /cancel、/check-in）。",
        "统一响应结构为 {code, message, data, traceId}，code = 0 表示成功，非 0 为业务错误码。",
        "鉴权使用 Authorization: Bearer <token>，Token 有效期 2 小时，过期或非法时返回 401。",
        "列表接口默认按时间倒序返回全部数据，数据量较大时可扩展 page/size 参数。",
        "时间统一使用 Asia/Shanghai 时区，日期使用 yyyy-MM-dd，时间戳使用 ISO-8601。",
    ])
    report.table(
        ["字段", "类型", "说明"],
        [
            ["code", "int", "0 成功；40001 参数错误；40101 未登录；40301 无权限；40401 不存在；409xx 业务冲突"],
            ["message", "string", "面向用户的提示信息"],
            ["data", "object / array", "业务数据，失败时为 null"],
            ["traceId", "string", "请求追踪号，同时写入响应头 X-Trace-Id"],
        ],
        caption="统一响应结构",
        widths=[2.8, 4.4, 9.2],
    )

    report.h2("5.2  鉴权与错误码")
    report.p("登录成功后服务端签发 JWT，载荷包含用户 ID、用户名、昵称与角色。JwtAuthFilter 在每次请求时解析 Token，"
             "查询账号状态后构造 Authentication；控制器通过 @AuthenticationPrincipal 获取当前用户。方法级权限使用"
             "@PreAuthorize 控制管理端接口，业务层再做数据归属校验。")
    report.table(
        ["错误码", "HTTP", "含义", "典型场景"],
        [
            ["40001", "400", "参数校验失败", "必填项为空、日期格式错误"],
            ["40101", "401", "未登录或 Token 失效", "未携带 Token、账号被禁用"],
            ["40301", "403", "无权限", "主人访问管理端、医生操作他人预约"],
            ["40401", "404", "资源不存在", "预约、宠物、账单不存在"],
            ["40901", "409", "号源已满", "并发抢最后一个号"],
            ["40902", "409", "重复预约", "同一宠物同一时段多次提交"],
            ["40905", "409", "库存不足", "处方数量超过药品库存"],
            ["40906", "409", "账单已支付", "重复点击支付"],
            ["40908", "409", "状态不允许", "跳过签到直接开始接诊"],
        ],
        caption="主要错误码",
        widths=[2.4, 1.8, 5.0, 8.0],
    )

    report.h2("5.3  接口清单")
    api_rows = [
        ["POST", "/api/auth/login", "登录", "公开"],
        ["POST", "/api/auth/register", "注册宠物主人", "公开"],
        ["GET", "/api/auth/me", "当前用户", "登录"],
        ["PUT", "/api/auth/profile", "修改资料", "登录"],
        ["PUT", "/api/auth/password", "修改密码", "登录"],
        ["GET", "/api/pets", "宠物列表", "主人"],
        ["POST", "/api/pets", "新增宠物", "主人"],
        ["PUT", "/api/pets/{id}", "编辑宠物", "主人"],
        ["DELETE", "/api/pets/{id}", "删除宠物", "主人"],
        ["GET", "/api/departments", "科室列表", "公开"],
        ["GET", "/api/vets?deptId=", "医生列表", "公开"],
        ["GET", "/api/vets/{id}/schedules?days=7", "医生排班", "公开"],
        ["GET", "/api/notices", "公告列表", "公开"],
        ["POST", "/api/appointments", "提交预约", "主人"],
        ["GET", "/api/appointments?status=", "预约列表", "登录"],
        ["GET", "/api/appointments/{id}", "预约详情（含病历/处方/账单）", "登录"],
        ["POST", "/api/appointments/{id}/cancel", "取消预约", "主人/管理员"],
        ["POST", "/api/appointments/{id}/check-in", "签到", "医生"],
        ["POST", "/api/appointments/{id}/start", "开始接诊", "医生"],
        ["POST", "/api/appointments/{id}/finish", "完成接诊并生成账单", "医生"],
        ["GET", "/api/vet/console", "医生工作台", "医生"],
        ["GET", "/api/vet/schedules", "医生本人排班", "医生"],
        ["GET", "/api/medicines", "可用药品", "登录"],
        ["GET", "/api/bills?status=", "账单列表", "登录"],
        ["POST", "/api/bills/{id}/pay", "支付账单", "主人"],
        ["GET", "/api/messages", "站内信", "登录"],
        ["GET", "/api/messages/unread-count", "未读数", "登录"],
        ["POST", "/api/messages/read-all", "全部已读", "登录"],
        ["GET", "/api/admin/dashboard", "经营看板", "管理员"],
        ["GET", "/api/admin/appointments", "预约总览", "管理员"],
        ["GET/POST/PUT/DELETE", "/api/admin/departments", "科室管理", "管理员"],
        ["GET/POST/PUT", "/api/admin/vets", "医生管理", "管理员"],
        ["GET/POST/PUT/DELETE", "/api/admin/schedules", "排班管理", "管理员"],
        ["GET/POST/PUT/DELETE", "/api/admin/medicines", "药品与库存", "管理员"],
        ["PUT", "/api/admin/users/{id}/status", "禁用/启用账号", "管理员"],
        ["GET/POST/PUT/DELETE", "/api/admin/notices", "公告管理", "管理员"],
    ]
    report.table(["方法", "路径", "说明", "权限"], api_rows,
                 caption="REST 接口清单", widths=[3.4, 8.0, 4.4, 1.8], font_size=8)

    report.h2("5.4  WebSocket 协议")
    report.p("客户端使用 ws://host/ws?token=<JWT> 建立连接，握手拦截器校验 Token 并把用户 ID 与角色写入会话属性。"
             "连接建立后服务端先回一条 {type:CONNECTED}，用于客户端确认；之后每当产生站内信，服务端会推送 "
             "{type:MESSAGE, message:{...}}。客户端也可发送 ping，服务端回复 PONG 用于保活。")
    report.code("""// 服务端推送
{ "type": "MESSAGE",
  "message": { "id": 12, "type": "APPOINTMENT", "title": "新的预约",
               "content": "布丁（DOG）预约了 2026-11-22 上午 的门诊",
               "bizType": "APPOINTMENT", "bizId": 18, "isRead": false } }

// 客户端保活
"ping"  ->  { "type": "PONG" }""")

    report.h2("5.5  报文示例")
    report.p("提交预约的请求体只需要宠物、排班与主诉三个字段，其余信息由服务端根据排班与医生档案补全，避免客户端伪造"
             "诊费或医生归属：")
    report.code("""POST /api/appointments
{ "petId": 1, "scheduleId": 19, "symptom": "连续两天呕吐，精神一般" }

HTTP/1.1 200 OK
{ "code": 0, "message": "ok",
  "data": { "id": 18, "apptNo": "A261119191635114", "workDate": "2026-11-22",
            "period": "AM", "queueNo": 1, "status": "BOOKED", "fee": 60.00 },
  "traceId": "9f3c1a7b2e4d4c21" }""")

    # ---------------- 第 6 章 ----------------
    report.h1("详细设计与实现")
    report.h2("6.1  预约挂号")
    report.p("预约服务首先校验角色与宠物归属，再检查排班状态、日期范围（未来 7 天）与当日截止时间（上午 11:30、"
             "下午 16:30），随后判断该宠物在该时段是否已有有效预约，最后调用条件更新占号。占号成功后再计算取号、"
             "写入预约与日志、发送消息，任何一步异常都会让整个事务回滚。")
    report.figure("sequence.png", "预约挂号时序（含并发占号）", width=16.0)
    report.p("状态流转通过 AppointmentLog 记录，主人端详情页据此渲染时间线。图 6-2 给出了预约的完整状态机，"
             "取消只能发生在已预约（管理员可取消已签到）阶段，完成就诊则要求状态为就诊中且尚未生成病历。")
    report.figure("state.png", "预约状态机", width=14.5)
    report.code("""@Transactional
public AppointmentView create(LoginUser user, CreateAppointmentRequest req) {
    Pet pet = petService.requireOwned(user, req.petId());
    Schedule schedule = scheduleRepository.findById(req.scheduleId())
            .orElseThrow(() -> BizException.notFound("排班不存在"));
    // 日期、时段、重复预约校验……
    if (scheduleRepository.reserve(schedule.getId()) == 0) {
        throw BizException.conflict(40901, "该时段号源已满");
    }
    int queueNo = appointmentRepository.maxQueueNo(schedule.getId()) + 1;
    // 写入预约、日志，发送站内信……
}""")

    report.h2("6.2  接诊与电子病历")
    report.p("医生工作台按医生 ID 与当天日期查询预约，按取号升序展示。签到与开始接诊是两个独立动作，每次动作都会"
             "校验预约是否分配给当前医生，并检查状态是否允许。接诊页左侧展示宠物档案与过敏史，右侧为病历表单，"
             "下方为处方编辑器；这些信息来自同一个预约详情接口，避免多次请求造成状态不一致。")
    report.p("病历与预约为一对一关系，数据库层设置唯一约束。完成就诊时先检查是否已存在病历，避免重复提交；病历保存后"
             "再创建处方与明细，最后生成账单并把预约置为已完成。")

    report.h2("6.3  处方与库存")
    report.p("处方编辑器支持按名称或编码搜索在用药品，并显示规格、单价与库存。医生添加药品后可修改数量、天数与用法"
             "用量，页面实时计算小计与药费合计。提交时服务端逐条执行条件扣减：")
    report.code("""int deducted = medicineRepository.deductStock(medicine.getId(), qty);
if (deducted == 0) {
    throw BizException.conflict(40905, "药品「" + medicine.getName() + "」库存不足，请调整处方");
}""")
    report.p("由于扣减与病历、账单写入处于同一事务，任何一条药品不足都会回滚整个接诊操作，预约仍停留在就诊中，"
             "医生可以调整处方后重新提交。药品库存低于预警线时，管理端看板与药品页会以红色标记提示补货。")

    report.h2("6.4  账单与支付")
    report.p("账单在完成就诊时自动生成，费用由诊费（下单时的医生诊费快照）与药费（处方明细合计）构成。支付接口先校验"
             "账单归属，再执行带状态条件的更新：")
    report.code("""@Modifying
@Query("update Bill b set b.status='PAID', b.payMethod=:method, b.paidAt=:paidAt " +
       "where b.id=:id and b.status='UNPAID'")
int pay(@Param("id") Long id, @Param("method") String method, @Param("paidAt") LocalDateTime paidAt);""")
    report.p("支付成功后给主人发送站内信，并在预约详情与账单页展示支付方式与时间。重复支付、并发支付都只会有一条"
             "成功，其余返回 409。")

    report.h2("6.5  消息通知")
    report.p("消息分为预约、账单、系统三类，落库后通过 WebSocket 推送给在线用户；离线用户下次登录时通过未读数与"
             "消息列表补拉。推送动作通过 AfterCommit 钩子延迟到事务提交之后，避免客户端收到尚未落库的消息而刷新不到。")
    report.p("三端顶部都有消息入口，未读数由 /api/messages/unread-count 获取；收到推送或标记已读后会刷新角标。"
             "医生端在主人下单、取消时收到提醒，主人端在签到、开始接诊、完成就诊、支付成功时收到提醒。")

    report.h2("6.6  权限与数据归属")
    report.p("权限分为三层：第一层是 URL 级过滤，未登录访问受保护接口返回 401；第二层是方法级注解，管理端接口统一"
             "使用 @PreAuthorize(\"hasRole('ADMIN')\")；第三层是数据归属校验，主人在读取宠物、预约、账单时校验 owner_id，"
             "医生在操作预约时校验 vet_id。三层校验分别位于配置、控制器与服务层，任何一层缺失都可能造成越权，"
             "因此实现时保持三者一致。")

    report.h2("6.7  前端设计")
    report.p("前端没有使用 Vue/React，也没有构建步骤。index.html 只负责挂载 #app 并加载 /js/app.js；app.js 实现"
             "hash 路由、三端骨架、未读数轮询与 WebSocket 重连；core.js 封装 REST 客户端、格式化、提示、弹窗与通用表单；"
             "views 目录按角色拆分为 login、owner、vet、admin 四个模块。")
    report.p("视觉上采用白底 + 青绿主色 + 暖橙点缀的设计系统，主人端为 480px 移动优先，医生端与管理端为桌面布局，"
             "在窄屏下自动折叠为顶部导航。所有交互（预约、开方、支付、CRUD）都不刷新页面，由 hash 路由与局部渲染完成。")
    report.code("""const routes = [
  { test: /^\\/u\\/home$/, page: owner.home, role: 'OWNER' },
  { test: /^\\/v\\/consult\\/(\\d+)$/, page: vet.consult, role: 'VET' },
  { test: /^\\/admin\\/dashboard$/, page: admin.dashboard, role: 'ADMIN' }
];
// 登录态与角色不匹配时自动跳转到对应首页""")

    # ---------------- 第 7 章 ----------------
    report.h1("系统运行与界面")
    report.h2("7.1  运行环境")
    report.table(
        ["项目", "要求", "说明"],
        [
            ["JDK", "21", "Spring Boot 3.5 最低要求 Java 17，本项目使用 21"],
            ["内存", "≥ 2GB", "默认堆内存即可运行演示数据"],
            ["数据库", "H2（内置）/ MySQL 8", "默认 H2 文件库，无需安装"],
            ["浏览器", "Chrome / Edge 最新版", "支持 ES Module 与 WebSocket"],
            ["端口", "8081", "可在 application.yml 中修改"],
        ],
        caption="运行环境",
        widths=[3.0, 5.6, 8.0],
    )
    report.p("双击“启动项目.bat”即可启动（首次运行会用 Maven 构建，之后直接运行 jar），浏览器访问 "
             "http://127.0.0.1:8081/u/login。演示账号如下：")
    report.table(
        ["角色", "账号", "密码", "说明"],
        [
            ["管理员", "admin", "admin123", "张院长，可见全部数据"],
            ["宠物主人", "user", "user123", "林小满，2 只宠物（团子、布丁）"],
            ["宠物主人", "user2", "user123", "陈嘉树，1 只宠物（奶昔）"],
            ["医生", "vet1", "vet123", "苏晓禾，内科，今日 3 位患者"],
            ["医生", "vet2", "vet123", "周砚清，外科"],
            ["医生", "vet3", "vet123", "何知夏，皮肤科"],
            ["医生", "vet4", "vet123", "顾南亭，影像科"],
            ["医生", "vet5", "vet123", "沈知遥，疫苗体检"],
        ],
        caption="演示账号",
        widths=[3.0, 3.2, 3.6, 6.8],
    )

    report.h2("7.2  界面展示")
    report.p("下面按端展示主要界面。主人端为移动优先布局，医生端与管理端为桌面布局。")
    report.shot("01-login.png", "三端统一登录页（角色切换与演示账号）", width=14.6)
    report.shot_grid([
        ("02-owner-home.png", "主人端首页：下次就诊、快捷入口、科室导航", 7.6),
        ("03-owner-pets.png", "宠物档案：体重、绝育与过敏史", 7.6),
    ], cell_width=8.1)
    report.shot_grid([
        ("04-owner-booking.png", "预约挂号：科室、医生、日期与号源", 7.6),
        ("05-owner-appointments.png", "我的预约：状态筛选与取号", 7.6),
    ], cell_width=8.1)
    report.shot("06-owner-detail.png", "预约详情：时间线、电子病历、处方与账单", width=7.4)
    report.shot_grid([
        ("07-owner-bills.png", "账单：费用构成与在线支付", 7.6),
        ("08-owner-messages.png", "消息中心：预约、账单与系统通知", 7.6),
    ], cell_width=8.1)
    report.shot("09-vet-console.png", "医生工作台：今日统计与候诊队列", width=15.2)
    report.shot("10-vet-consult.png", "接诊页：病历表单与处方编辑器", width=15.2)
    report.shot("11-admin-dashboard.png", "管理看板：KPI、趋势、科室分布与库存预警", width=15.2)
    report.shot_grid([
        ("12-admin-appointments.png", "预约管理：全量查询与取消", 7.9),
        ("16-admin-medicines.png", "药品库存：低库存标记与入库", 7.9),
    ], cell_width=8.2)
    report.shot_grid([
        ("13-admin-departments.png", "科室管理", 7.9),
        ("14-admin-vets.png", "医生管理", 7.9),
    ], cell_width=8.2)
    report.shot_grid([
        ("15-admin-schedules.png", "排班管理：批量生成与停诊", 7.9),
        ("17-admin-users.png", "用户管理：禁用与重置密码", 7.9),
    ], cell_width=8.2)
    report.shot("18-admin-notices.png", "公告管理：发布、编辑与下架", width=8.2)

    # ---------------- 第 8 章 ----------------
    report.h1("系统测试")
    report.h2("8.1  测试环境与方法")
    report.table(
        ["项目", "内容"],
        [
            ["操作系统", "Windows 11"],
            ["运行时", "JDK 21.0.13，Spring Boot 3.5.15"],
            ["数据库", "H2 2.3（内存模式，验证后切换文件模式）"],
            ["测试工具", "Python 3.12 urllib 脚本、Node.js 24 内置 WebSocket"],
            ["测试方式", "接口级端到端测试 + 边界/并发测试 + 浏览器手工验收"],
        ],
        caption="测试环境",
        widths=[3.2, 12.8],
    )

    report.h2("8.2  功能测试")
    report.table(
        ["编号", "测试项", "操作", "预期结果", "结果"],
        [
            ["T01", "登录", "三种角色分别登录", "返回 Token 与角色", "通过"],
            ["T02", "宠物档案", "新增、编辑、删除宠物", "列表实时更新", "通过"],
            ["T03", "预约挂号", "选择排班并提交", "生成预约号与取号，号源 -1", "通过"],
            ["T04", "重复预约", "同一宠物同一时段再次提交", "返回 409 并提示", "通过"],
            ["T05", "签到", "医生对已预约记录签到", "状态变为已签到", "通过"],
            ["T06", "开始接诊", "医生对已签到记录开始接诊", "状态变为就诊中", "通过"],
            ["T07", "完成就诊", "填写病历并开方提交", "生成病历、处方、账单", "通过"],
            ["T08", "库存扣减", "开方后查看药品库存", "按数量减少", "通过"],
            ["T09", "账单支付", "主人支付待支付账单", "状态变为已支付", "通过"],
            ["T10", "重复支付", "再次支付同一账单", "返回 409", "通过"],
            ["T11", "取消预约", "主人取消已预约记录", "状态取消，号源恢复", "通过"],
            ["T12", "消息通知", "下单/接诊/支付后查看消息", "收到对应站内信与角标", "通过"],
            ["T13", "管理看板", "管理员打开看板", "KPI、趋势与预警正确", "通过"],
            ["T14", "药品入库", "管理员入库并查看库存", "库存增加", "通过"],
            ["T15", "排班生成", "管理员批量生成排班", "新增时段，已存在则跳过", "通过"],
            ["T16", "账号禁用", "管理员禁用主人账号", "该账号无法登录", "通过"],
        ],
        caption="功能测试用例",
        widths=[1.3, 3.0, 5.2, 5.5, 1.4],
        font_size=8,
    )

    report.h2("8.3  边界与并发测试")
    report.table(
        ["编号", "场景", "预期", "结果"],
        [
            ["E01", "主人访问 /api/admin/**", "403", "通过"],
            ["E02", "医生访问管理端看板", "403", "通过"],
            ["E03", "主人读取他人宠物档案", "403", "通过"],
            ["E04", "容量为 1 的时段被两人同时预约", "1 成功、1 返回 409", "通过"],
            ["E05", "取消预约后号源恢复", "剩余号源 +1", "通过"],
            ["E06", "处方数量超过库存", "409，且病历/库存回滚", "通过"],
            ["E07", "就诊中重复签到", "409", "通过"],
            ["E08", "禁用账号后登录", "401", "通过"],
            ["E09", "未登录访问受保护接口", "401", "通过"],
            ["E10", "预约超过 7 天或已过期时段", "400", "通过"],
        ],
        caption="边界与并发测试",
        widths=[1.3, 8.0, 5.0, 1.6],
        font_size=8.5,
    )

    report.h2("8.4  测试结果")
    report.p("执行 python scripts/test_api.py，主链路全部通过，关键输出如下：")
    report.code("""[PASS] 创建预约 — A261119191635114 · 2026-11-22 AM · 取号 1
[PASS] 同一宠物同一时段重复预约被拦截 — HTTP 409 · 这只宠物在该时段已有预约
[PASS] 号源原子递减 — 8 → 7
[PASS] 签到 → 开始接诊 — IN_CONSULT
[PASS] 完成就诊并生成病历 / 处方 / 账单 — 账单 B261119191635737 = ¥181.0
[PASS] 处方扣减库存 — M001 60→58，M004 40→39
[PASS] 账单支付 — B261119191635737 ¥181.0 · WECHAT
[PASS] 重复支付被拦截 — HTTP 409 · 该账单已支付，请勿重复操作
ALL API CHECKS PASSED""")
    report.p("执行 python scripts/test_edges.py，越权、满号、库存回滚、状态机与账号禁用等 11 项检查全部通过；"
             "执行 node scripts/test_ws.mjs，医生端在 1 秒内收到新预约推送：")
    report.code("""WS OK: 新的预约 — 布丁（DOG）预约了 2026-11-23 上午 的门诊
ALL WS CHECKS PASSED""")

    report.h2("8.5  缺陷与修复")
    report.table(
        ["问题", "原因", "修复方式"],
        [
            ["Spring 无法解析 @RequestParam 名称", "javac 未带 -parameters", "编译参数加入 -parameters，Maven 父工程默认开启"],
            ["H2 文件库偶发只读", "沙箱文件 ACL 导致 Files.isWritable 为 false", "换用普通目录/内存模式验证，交付环境正常"],
            ["预约页出现横向滚动", "grid 子项默认 min-width:auto，日期条撑宽父容器", "对卡片与布局容器设置 min-width:0"],
            ["主人端取号样式错乱", "queue-no 类与医生端队列样式冲突", "改为 queue-number 并为医生端样式加作用域"],
            ["消息未读圆点位置偏移", "伪元素绝对定位缺少定位父级", "改为 flex 子项，随消息卡片对齐"],
        ],
        caption="主要缺陷与修复",
        widths=[5.2, 5.4, 5.6],
        font_size=8.5,
    )

    # ---------------- 第 9 章 ----------------
    report.h1("部署与运维")
    report.h2("9.1  本地启动")
    report.p("项目提供“启动项目.bat”和 scripts/start.ps1 两个入口。首次运行会检查 target/pawcare.jar 是否存在，"
             "不存在则调用 Maven 构建；随后以 java -jar 启动并自动打开浏览器。默认使用 8081 端口，数据写入 "
             "backend/data/pawcare.mv.db，删除该目录即可重置演示数据。")
    report.code("""cd backend
mvn -DskipTests package
java -jar target/pawcare.jar
# 打开 http://127.0.0.1:8081/u/login""")

    report.h2("9.2  Docker Compose 部署")
    report.p("deploy 目录提供 MySQL 8 + 应用 + Nginx 三容器编排。应用以 mysql profile 启动，Nginx 负责静态资源与"
             "/api、/ws 反向代理，并为 WebSocket 配置 Upgrade 头。")
    report.code("""cd deploy
copy .env.example .env
docker compose up -d --build
# 浏览器访问 http://服务器IP/""")

    report.h2("9.3  切换到 MySQL")
    report.p("创建数据库与账号后，执行 sql/schema.sql 建表，再以 mysql profile 启动即可。JPA 的 ddl-auto 为 update，"
             "即使不执行脚本也会自动建表。生产环境必须修改 JWT 密钥与数据库密码，并在 Nginx 上配置 HTTPS。")
    report.table(
        ["服务", "端口", "说明"],
        [
            ["应用", "8081", "Spring Boot 内嵌 Tomcat"],
            ["MySQL", "3306", "仅容器网络内访问"],
            ["Nginx", "80 / 443", "静态资源与反向代理"],
            ["H2 控制台", "8081/h2-console", "仅开发环境开启"],
        ],
        caption="端口规划",
        widths=[3.6, 4.0, 8.4],
    )

    # ---------------- 第 10 章 ----------------
    report.h1("总结与展望")
    report.h2("10.1  工作总结")
    report.p("本文完成了一个基于 Spring Boot 的宠物医院管理系统，覆盖宠物主人、医生、管理员三类角色和档案、预约、"
             "接诊、处方、库存、账单、消息、看板八个模块。系统以状态机组织预约生命周期，以条件更新解决号源、库存与"
             "支付的并发问题，以 JWT 与数据归属校验保证安全，以 WebSocket 提供实时提醒。前后端均可在无 Node、"
             "无 MySQL 的环境下直接运行，降低了演示门槛。")
    report.p("在工程实践上，项目配套了建表脚本、Docker 部署、自动化测试与设计文档，形成了从需求到验收的完整闭环。"
             "测试表明，主链路与边界场景均符合预期，系统可以作为课程设计成果提交，也可以作为小型宠物医院的原型。")

    report.h2("10.2  不足与改进")
    report.bullets([
        "未接入真实支付、短信、地图与微信登录；当前支付为模拟，生产环境需要对接支付网关并处理回调与对账。",
        "排班目前按上午/下午两个粗粒度时段，尚未细分到具体时间点与医生停诊请假；后续可引入时间片与候补队列。",
        "病历仅支持文本，缺少检验检查、影像附件与模板；可扩展附件上传与结构化诊断编码。",
        "统计仅覆盖近 7 天与当月，缺少同比、环比与医生绩效；可将统计查询下沉到物化视图或定时任务。",
        "前端为原生实现，复杂交互的复用成本高于组件框架；若功能继续扩张，可迁移到 Vue/React 并保留现有 REST 契约。",
    ])

    report.h2("10.3  工作量与分工")
    report.table(
        ["阶段", "主要产出", "投入（人日）"],
        [
            ["需求与设计", "需求规格、ER 图、接口清单", "3"],
            ["后端实现", "14 张表、8 个模块、40+ 接口", "8"],
            ["前端实现", "三端 16 个页面、设计系统", "6"],
            ["测试与修复", "API/边界/WS 测试、缺陷修复", "3"],
            ["文档与部署", "设计文档、截图、Docker、答辩材料", "3"],
        ],
        caption="工作量统计",
        widths=[4.0, 8.4, 3.6],
    )
    report.figure("gantt.png", "四周实施计划", width=14.5)
    report.p("若两人协作，可按“身份与档案主线”和“预约就诊主线”拆分：前者负责认证、宠物、科室医生、排班与管理端框架，"
             "后者负责预约、接诊、处方、账单、消息与主人端页面；两人都需要能独立演示自己负责的链路。")

    # 参考文献
    report.h1("参考文献")
    refs = [
        "[1] Spring. Spring Boot Reference Documentation (3.5.x) [EB/OL]. https://docs.spring.io/spring-boot/.",
        "[2] Spring. Spring Data JPA Reference Documentation [EB/OL]. https://docs.spring.io/spring-data/jpa/.",
        "[3] Spring. Spring Security Reference [EB/OL]. https://docs.spring.io/spring-security/.",
        "[4] IETF. RFC 7519: JSON Web Token (JWT) [S]. 2015.",
        "[5] IETF. RFC 6455: The WebSocket Protocol [S]. 2011.",
        "[6] Oracle. MySQL 8.0 Reference Manual [EB/OL]. https://dev.mysql.com/doc/refman/8.0/en/.",
        "[7] 张海藩, 牟永敏. 软件工程导论（第 6 版）[M]. 北京: 清华大学出版社, 2013.",
    ]
    for ref in refs:
        paragraph = doc.add_paragraph()
        paragraph.paragraph_format.line_spacing = 1.4
        paragraph.paragraph_format.space_after = Pt(4)
        paragraph.paragraph_format.left_indent = Cm(0.6)
        paragraph.paragraph_format.first_line_indent = Cm(-0.6)
        run = paragraph.add_run(ref)
        set_run_font(run, 9.5)

    # 附录
    report.h1("附录 A  数据库建表脚本（节选）")
    report.code("""CREATE TABLE appointment (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  appt_no       VARCHAR(32)  NOT NULL,
  owner_id      BIGINT       NOT NULL,
  pet_id        BIGINT       NOT NULL,
  vet_id        BIGINT       NOT NULL,
  dept_id       BIGINT       NOT NULL,
  schedule_id   BIGINT       NOT NULL,
  work_date     DATE         NOT NULL,
  period        VARCHAR(4)   NOT NULL,
  queue_no      INT          NOT NULL,
  symptom       VARCHAR(500) NULL,
  status        VARCHAR(16)  NOT NULL,
  fee           DECIMAL(10,2) NULL,
  source        VARCHAR(16)  NULL,
  checked_in_at DATETIME     NULL,
  started_at    DATETIME     NULL,
  finished_at   DATETIME     NULL,
  cancelled_at  DATETIME     NULL,
  cancel_reason VARCHAR(200) NULL,
  created_at    DATETIME     NULL,
  updated_at    DATETIME     NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_appt_no (appt_no),
  KEY idx_appt_owner (owner_id),
  KEY idx_appt_vet_date (vet_id, work_date),
  KEY idx_appt_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;""")
    report.p("完整的 14 张表建表语句见 sql/schema.sql，与 JPA 实体一一对应，可直接在 MySQL 8 中执行。")

    report.h1("附录 B  测试与验收清单")
    report.table(
        ["验收项", "对应证据"],
        [
            ["前端增删改 → 后端 → 数据库", "管理端科室/医生/药品/排班的增删改；主人端预约与支付；H2/MySQL 数据变化"],
            ["多端互动", "主人下单后医生端 1 秒内收到 WebSocket 消息；接诊、支付后主人收到站内信"],
            ["自动化测试", "test_api.py、test_edges.py、test_ws.mjs 全部通过，输出见第 8 章"],
            ["可部署", "Docker Compose + Nginx 配置齐全，支持公网访问与 WebSocket 升级"],
            ["文档完整", "本报告、README、方案速览、验收记录、接口清单与截图"],
        ],
        caption="验收对照",
        widths=[6.0, 10.0],
    )

    doc.save(OUT)
    print("saved", OUT)


if __name__ == "__main__":
    build()
