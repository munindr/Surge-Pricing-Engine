"""Builds the terminal screenshot images and the 3-page PDF report for
MindMatrix Task 3 from the real captured console transcripts.

Usage (from the project root):
    pip install pillow reportlab
    python docs/report/build_report.py

Before publishing, replace GITHUB_LINK below with the public repository URL
and run the script again to regenerate the report PDF.
"""

import os

from PIL import Image as PILImage, ImageDraw, ImageFont
from reportlab.lib.colors import HexColor
from reportlab.lib.enums import TA_LEFT
from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import ParagraphStyle
from reportlab.pdfgen import canvas
from reportlab.platypus import (
    BaseDocTemplate,
    Frame,
    Image as RLImage,
    PageBreak,
    PageTemplate,
    Paragraph,
    Spacer,
    Table,
    TableStyle,
)

REPORT_DIR = os.path.dirname(os.path.abspath(__file__))
PROJECT = os.path.dirname(os.path.dirname(REPORT_DIR))
SAMPLES = os.path.join(PROJECT, "docs", "samples")
IMAGES = os.path.join(REPORT_DIR, "images")
REPORT = os.path.join(REPORT_DIR, "Task3_Report.pdf")

# Replace this placeholder with the public GitHub URL before final submission.
GITHUB_LINK = "[ADD PUBLIC GITHUB REPOSITORY LINK]"

# ---------------------------------------------------------------------------
# 1. Terminal screenshot rendering
# ---------------------------------------------------------------------------

# Windows Consolas; on macOS/Linux set these two paths to any monospace TTF.
CONSOLA = r"C:\Windows\Fonts\consola.ttf"
CONSOLA_BOLD = r"C:\Windows\Fonts\consolab.ttf"
S = 2  # supersampling factor

FONT_SIZE = 14
LINE_HEIGHT = 18
PAD_X = 15
PAD_TOP = 9
PAD_BOTTOM = 12
TITLE_H = 32
RADIUS = 10

BG = (13, 17, 23, 255)          # #0d1117
TITLE_BG = (22, 27, 34, 255)    # #161b22
BORDER = (48, 54, 61, 255)      # #30363d
BODY = (214, 221, 230, 255)     # #d6dde6
HEADING = (121, 192, 255, 255)  # #79c0ff
KEY = (255, 211, 122, 255)      # #ffd37a
PROMPT = (126, 231, 135, 255)   # #7ee787
TITLE_TEXT = (139, 148, 158, 255)

HEADING_TOKENS = (
    "PRICING EXPLANATION",
    "BASE FARE",
    "SURGE FACTORS",
    "FINAL PRICE",
    "DRIVER ALLOCATION",
    "STEP ",
    "BUILT-IN DEMO",
    "DEMO SUMMARY",
    "ADD A DRIVER",
    "NEW RIDE REQUEST",
    "PRICING RULES",
)
KEY_TOKENS = (
    "CAP APPLIED",
    "FINAL RIDE PRICE",
    "FINAL QUOTED PRICE",
    "Outcome :",
    "TAKEAWAY",
)
PROMPT_PREFIXES = (
    "Driver name:",
    "Vehicle number",
    "Vehicle type",
    "Duty status",
    "Rider name:",
    "Pickup location:",
    "Drop location:",
    "Distance in km",
    "Pickup time",
    "Weather (",
    "Flight delay in",
    "Select an option:",
    "Driver ID",
    "New duty status",
    "Ride ID",
)


def classify(line):
    stripped = line.strip()
    if any(stripped.startswith(tok) for tok in HEADING_TOKENS):
        return "bold", HEADING
    if any(tok in stripped for tok in KEY_TOKENS):
        return "bold", KEY
    if any(stripped.startswith(prefix) for prefix in PROMPT_PREFIXES):
        return "regular", PROMPT
    if stripped.startswith("[OK]"):
        return "regular", PROMPT
    return "regular", BODY


def render_terminal(lines, title, out_path):
    lines = [line.rstrip() for line in lines]
    while lines and not lines[0].strip():
        lines.pop(0)
    while lines and not lines[-1].strip():
        lines.pop()

    font = ImageFont.truetype(CONSOLA, FONT_SIZE * S)
    font_bold = ImageFont.truetype(CONSOLA_BOLD, FONT_SIZE * S)
    title_font = ImageFont.truetype(CONSOLA, int(11.5 * S))

    max_line_px = max(font.getlength(line) for line in lines) / S
    width = int(max(640, max_line_px + 2 * PAD_X + 2))
    height = TITLE_H + PAD_TOP + len(lines) * LINE_HEIGHT + PAD_BOTTOM

    W, H = width * S, height * S
    img = PILImage.new("RGBA", (W, H), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)

    # Window body and title bar
    draw.rounded_rectangle([0, 0, W - 1, H - 1], radius=RADIUS * S, fill=BG)
    draw.rounded_rectangle([0, 0, W - 1, TITLE_H * S - 1], radius=RADIUS * S, fill=TITLE_BG)
    draw.rectangle([0, (TITLE_H * S) // 2, W - 1, TITLE_H * S - 1], fill=TITLE_BG)
    draw.line([(0, TITLE_H * S), (W, TITLE_H * S)], fill=BORDER, width=S)
    draw.rounded_rectangle([0, 0, W - 1, H - 1], radius=RADIUS * S, outline=BORDER, width=S)

    # Traffic-light dots and title
    cy = TITLE_H * S // 2
    for index, color in enumerate(((255, 95, 86, 255), (255, 189, 46, 255), (39, 201, 63, 255))):
        cx = int((19 + index * 19) * S)
        r = int(5.2 * S)
        draw.ellipse([cx - r, cy - r, cx + r, cy + r], fill=color)
    title_x = 72 * S
    tb = title_font.getbbox(title)
    title_y = cy - (tb[3] - tb[1]) / 2 - tb[1]
    draw.text((title_x, title_y), title, font=title_font, fill=TITLE_TEXT)

    # Body text
    y = TITLE_H + PAD_TOP
    for line in lines:
        style, color = classify(line)
        use_font = font_bold if style == "bold" else font
        if line.strip():
            # draw.text works in supersampled pixels, so scale the layout coordinates.
            draw.text((PAD_X * S, y * S), line, font=use_font, fill=color)
        y += LINE_HEIGHT

    final = img.resize((width, height), PILImage.LANCZOS)
    os.makedirs(os.path.dirname(out_path), exist_ok=True)
    final.save(out_path, "PNG", optimize=True)
    return width, height


# ---------------------------------------------------------------------------
# 2. PDF styles and helpers
# ---------------------------------------------------------------------------

PAGE_W, PAGE_H = A4
MARGIN_X = 36
TOP_MARGIN = 30
BOTTOM_MARGIN = 34
FRAME_W = PAGE_W - 2 * MARGIN_X

NAVY = HexColor("#0b3d6b")
INK = HexColor("#1f2937")
MUTED = HexColor("#4b5563")
RULE = HexColor("#c9d3df")
HEADER_BG = HexColor("#e8eef6")
PLACEHOLDER = HexColor("#b42318")


def make_styles():
    return {
        "title": ParagraphStyle("title", fontName="Helvetica-Bold", fontSize=17.2, leading=20.6,
                                textColor=NAVY, spaceAfter=2),
        "subtitle": ParagraphStyle("subtitle", fontName="Helvetica", fontSize=9.6, leading=12.2,
                                   textColor=HexColor("#333b47"), spaceAfter=4),
        "meta": ParagraphStyle("meta", fontName="Helvetica", fontSize=7.6, leading=9.6,
                               textColor=HexColor("#465366")),
        "h1": ParagraphStyle("h1", fontName="Helvetica-Bold", fontSize=10.8, leading=13.2,
                             textColor=NAVY, spaceBefore=6.5, spaceAfter=2.4),
        "h2": ParagraphStyle("h2", fontName="Helvetica-Bold", fontSize=9.0, leading=11.2,
                             textColor=HexColor("#123a5c"), spaceBefore=3.2, spaceAfter=1.4),
        "body": ParagraphStyle("body", fontName="Helvetica", fontSize=8.65, leading=11.05,
                               textColor=INK, spaceAfter=2.8, alignment=TA_LEFT),
        "body_tight": ParagraphStyle("body_tight", fontName="Helvetica", fontSize=8.5, leading=10.7,
                                     textColor=INK, spaceAfter=1.8),
        "bullet": ParagraphStyle("bullet", fontName="Helvetica", fontSize=8.45, leading=10.75,
                                 textColor=INK, leftIndent=10, bulletIndent=1, spaceAfter=1.1),
        "caption": ParagraphStyle("caption", fontName="Helvetica-Oblique", fontSize=7.75, leading=9.7,
                                  textColor=MUTED, spaceBefore=2.5, spaceAfter=5),
        "small": ParagraphStyle("small", fontName="Helvetica", fontSize=7.95, leading=10.15,
                                textColor=INK, spaceAfter=1.6),
        "cell": ParagraphStyle("cell", fontName="Helvetica", fontSize=7.7, leading=9.25,
                               textColor=INK),
        "cell_bold": ParagraphStyle("cell_bold", fontName="Helvetica-Bold", fontSize=7.7, leading=9.25,
                                    textColor=HexColor("#123a5c")),
        "cell_head": ParagraphStyle("cell_head", fontName="Helvetica-Bold", fontSize=7.7, leading=9.25,
                                    textColor=HexColor("#123a5c")),
    }


def P(text, style):
    return Paragraph(text, style)


def make_table(rows, col_widths, header=True):
    data = []
    for r_index, row in enumerate(rows):
        data.append([P(cell, styles["cell_head"] if header and r_index == 0 else
                       (styles["cell_bold"] if c_index == 0 and not (header and r_index == 0) else styles["cell"]))
                     for c_index, cell in enumerate(row)])
    table = Table(data, colWidths=col_widths, repeatRows=1 if header else 0)
    commands = [
        ("VALIGN", (0, 0), (-1, -1), "TOP"),
        ("LEFTPADDING", (0, 0), (-1, -1), 3.5),
        ("RIGHTPADDING", (0, 0), (-1, -1), 3.5),
        ("TOPPADDING", (0, 0), (-1, -1), 2.3),
        ("BOTTOMPADDING", (0, 0), (-1, -1), 2.3),
        ("LINEBELOW", (0, 0), (-1, -2), 0.35, RULE),
        ("BOX", (0, 0), (-1, -1), 0.5, RULE),
    ]
    if header:
        commands += [
            ("BACKGROUND", (0, 0), (-1, 0), HEADER_BG),
            ("LINEBELOW", (0, 0), (-1, 0), 0.5, RULE),
        ]
    table.setStyle(TableStyle(commands))
    return table


def figure(path, width):
    from PIL import Image as PILImageSize
    with PILImageSize.open(path) as im:
        w, h = im.size
    img = RLImage(path, width=width, height=width * h / w)
    img.hAlign = "CENTER"
    return img


# ---------------------------------------------------------------------------
# 3. Build the report
# ---------------------------------------------------------------------------

styles = make_styles()


def build_story():
    story = []

    # ---------------- Page 1 ----------------
    story.append(P("Task 3: Dynamic Surge-Pricing and Slot Allocation Engine", styles["title"]))
    story.append(P("Java console application for an airport shuttle and intercity cab aggregator "
                   "- implementation report with console screenshots", styles["subtitle"]))
    meta = (
        "MindMatrix Task 3 &nbsp;|&nbsp; Technology: Java (JDK 17+, tested on JDK 21) &nbsp;|&nbsp; "
        "Application type: console-based &nbsp;|&nbsp; Source: 21 classes, zero external dependencies "
        "&nbsp;|&nbsp; Tests: 335 checks passed &nbsp;|&nbsp; Public GitHub repository: "
        f"<font color='#b42318'><b>{GITHUB_LINK}</b></font>"
    )
    story.append(Table([[P(meta, styles["meta"])]], colWidths=[FRAME_W],
                       style=TableStyle([
                           ("BACKGROUND", (0, 0), (-1, -1), HexColor("#eef3f8")),
                           ("BOX", (0, 0), (-1, -1), 0.5, HexColor("#c9d3df")),
                           ("LEFTPADDING", (0, 0), (-1, -1), 5),
                           ("RIGHTPADDING", (0, 0), (-1, -1), 5),
                           ("TOPPADDING", (0, 0), (-1, -1), 3),
                           ("BOTTOMPADDING", (0, 0), (-1, -1), 3),
                       ])))

    story.append(P("1. Overview of the solution and implementation approach", styles["h1"]))
    story.append(P(
        "An airport shuttle and intercity cab aggregator loses profit when static fares ignore sudden demand "
        "from rain, flight delays, weekends and peak hours, and when the same driver is assigned overlapping "
        "pickups. This project is a Java console application that solves both problems in one dispatch flow. "
        "Every ride request is priced from five live factors and is immediately matched to an available driver "
        "whose schedule can accommodate the whole trip window. If no driver is free, the request is rejected "
        "rather than double-booked.", styles["body"]))
    story.append(P(
        "The code is split into five packages: <b>model</b> (validated domain objects <i>RideInput</i>, "
        "<i>Driver</i>, <i>TimeSlot</i>, <i>RideRequest</i>), <b>pricing</b> (stateless <i>SurgePricingEngine</i>, "
        "single-source <i>PricingPolicy</i> constants and immutable <i>FareBreakdown</i>), <b>service</b> "
        "(<i>RideDispatchService</i> owning drivers and rides, building demand snapshots and allocating drivers), "
        "<b>ui</b> (<i>ConsoleApp</i> and <i>ConsoleFormatter</i>) and <b>util</b> (parsing, time and formatting "
        "helpers). <i>ConsoleApp</i> accepts any <i>Reader</i> and <i>PrintWriter</i>, so the complete interactive "
        "flow is testable without a real terminal. Only the Java standard library is used; the project builds with "
        "<i>javac</i> and keeps all state in memory.", styles["body"]))

    story.append(P("2. Features and functionalities implemented", styles["h1"]))
    feature_rows = [
        ["Feature", "Behaviour implemented"],
        ["Console input and validation",
         "Menu to add drivers (name, vehicle number, vehicle type, duty status), change duty status and request "
         "rides (rider, pickup, drop, distance 0.1-500 km, 24-hour pickup time, weather, flight delay 0-600 min). "
         "Invalid entries explain the problem and return to the menu without losing state."],
        ["Dynamic surge pricing",
         "Combines distance band, time-of-day band, weather, flight-delay band and the live demand ratio "
         "(free on-duty drivers / active requests overlapping the slot) into one surge multiplier."],
        ["Maximum price caps",
         "Surge multiplier is clamped at x3.00 and the final fare is capped at Rs. 2,000 per ride. The "
         "explanation reports whenever either cap applies and shows the saving from the fare cap."],
        ["Automatic allocation and conflict prevention",
         "Allocates the least-loaded free on-duty driver and rejects requests when no driver is free. A driver "
         "is never assigned two rides with overlapping slots; touching slots are allowed, off-duty drivers are "
         "excluded, and cancellation releases the slot."],
        ["Transparent pricing and operational views",
         "Every request prints a full Pricing Explanation plus the allocation outcome. Views include the driver "
         "roster, ride board with full-detail lookup, per-driver schedule and a pricing rule sheet."],
        ["Built-in demo and automated tests",
         "Option 8 runs an 8-request 'rainy Friday evening' scenario on an isolated dispatcher copy. A dependency-"
         "free self-test suite checks 335 pricing, allocation, formatting and console assertions."],
    ]
    story.append(make_table(feature_rows, [118, FRAME_W - 118]))
    story.append(Spacer(1, 2))

    story.append(P("3. Working logic of major features", styles["h1"]))
    story.append(P(
        "<b>Base fare and surge pipeline.</b> Estimated travel minutes = ceil(distance / 30 km/h x 60), minimum 1. "
        "Base fare = Rs. 40 flag-fall + distance x Rs. 13.00 + travel minutes x Rs. 1.50. Five independent factors "
        "are multiplied; the product is computed in BigDecimal, rounded to four decimals and clamped to x3.00. "
        "Surged fare = base fare x applied multiplier; the final price is that value rounded half-up to the nearest "
        "rupee and limited to Rs. 2,000.", styles["body"]))
    factor_rows = [
        ["Factor", "Bands and multipliers (time windows are half-open)"],
        ["1. Distance", "0-5 km x1.00 &nbsp; | &nbsp; more than 5-15 km x1.08 &nbsp; | &nbsp; more than 15-30 km x1.15 "
                        "&nbsp; | &nbsp; more than 30 km x1.25"],
        ["2. Time of day", "07:00-09:59 x1.25 &nbsp; | &nbsp; 17:00-20:59 x1.25 &nbsp; | &nbsp; 22:00-04:59 (late night) "
                           "x1.20 &nbsp; | &nbsp; all other times x1.00"],
        ["3. Weather", "Clear x1.00 &nbsp; | &nbsp; Rain x1.20 &nbsp; | &nbsp; Heavy rain x1.35 &nbsp; | &nbsp; Storm x1.50"],
        ["4. Flight delay", "0 min x1.00 &nbsp; | &nbsp; 1-30 min x1.08 &nbsp; | &nbsp; 31-60 min x1.15 &nbsp; | &nbsp; "
                            "more than 60 min x1.20"],
        ["5. Demand ratio", "2.00 or higher x1.00 &nbsp; | &nbsp; 1.00-1.99 x1.10 &nbsp; | &nbsp; 0.50-0.99 x1.30 &nbsp; | "
                            "&nbsp; 0.25-0.49 x1.55 &nbsp; | &nbsp; below 0.25 (including 0 free drivers) x1.85"],
    ]
    story.append(make_table(factor_rows, [66, FRAME_W - 66]))
    story.append(Spacer(1, 2.5))
    story.append(P(
        "<b>Slot allocation, conflict prevention and demand ratio.</b> A request becomes a driver slot "
        "[pickup, pickup + travel minutes + 10-minute pickup/handover buffer). Because the interval is half-open, a "
        "ride ending at 10:30 and one starting at 10:30 do not conflict, while any shared minute does: "
        "<i>overlaps(A, B) = startA &lt; endB and startB &lt; endA</i>. Before pricing, the dispatcher builds a "
        "<i>DemandSnapshot</i>: availableDrivers = on-duty drivers with no assigned ride overlapping the slot; "
        "activeRequests = existing ASSIGNED rides overlapping the slot plus the new request; ratio = availableDrivers "
        "/ activeRequests. Allocation then chooses the free candidate with the fewest assigned rides, then fewest "
        "total scheduled minutes, then registration order, so a driver can never hold two overlapping rides. With no "
        "candidate, the request is saved as REJECTED with its reason and quoted (not charged) fare; it holds no slot "
        "and does not count as active demand later. Cancelling an ASSIGNED ride sets it to CANCELLED and immediately "
        "frees the slot. Off-duty drivers keep existing rides but receive no new work.", styles["body"]))
    story.append(P(
        "<b>Worked example (built-in demo R5).</b> 42 km, pickup 18:50, Storm, 90-minute flight delay, 2 free on-duty "
        "drivers and 3 active requests. Base fare = 40 + (42 x 13 = 546) + (84 x 1.5 = 126) = Rs. 712.00. Factors: "
        "distance 1.25 x evening peak 1.25 x storm 1.50 x delay 1.20 x demand (2/3 = 0.67, so x1.30) = 3.65625, shown "
        "as x3.6563. The multiplier cap clamps it to x3.00, giving Rs. 712.00 x 3 = Rs. 2,136.00; the fare cap then "
        "limits the ride to Rs. 2,000.00, saving the rider Rs. 136.00.", styles["body"]))
    story.append(PageBreak())

    # ---------------- Page 2 ----------------
    story.append(P("4. Console execution screenshots: inputs, pricing and allocation", styles["h1"]))
    story.append(P(
        "Figure 1 is a real interactive session captured from the running application "
        "(<i>docs/samples/manual_session.txt</i>): Ramesh Kumar and Priya Nair were added on duty and Imran Khan off "
        "duty first. The block starts at the ride prompt for Aarav Mehta and ends with the "
        "<i>[OK]</i> confirmation line after the allocation reason; typed inputs appear after each prompt and every "
        "price line is produced by the pricing engine.", styles["body"]))
    fig1_path = os.path.join(IMAGES, "fig1_manual_booking.png")
    story.append(figure(fig1_path, 500))
    story.append(P(
        "Figure 1 - Interactive console booking: prompted inputs, base fare, five surge factors, cap checks, final "
        "fare (Rs. 964.00), automatic allocation to D1 and the one-line confirmation.",
        styles["caption"]))
    story.append(P("Reading the output", styles["h2"]))
    bullets = [
        "Prompt answers: distance 24.5 km, pickup 18:30, weather heavy rain, flight delay 45 minutes.",
        "Base fare: Rs. 40 flag-fall + (24.5 x 13 = Rs. 318.50) + (49 x 1.50 = Rs. 73.50) = Rs. 432.00. "
        "Travel minutes = ceil(24.5 / 30 x 60) = 49.",
        "Demand snapshot: 2 on-duty drivers are free and 1 active request exists, so ratio = 2.00 -> x1.00. Raw "
        "multiplier = 1.15 x 1.25 x 1.35 x 1.15 x 1.00 = 2.23171875 -> x2.2317, below the x3.00 multiplier cap.",
        "Fare: Rs. 432.00 x 2.2317 = Rs. 964.0944 -> rounded to the nearest rupee = Rs. 964.00, below the Rs. 2,000 "
        "fare cap.",
        "Driver slot: 18:30-19:29 = 49 billable travel minutes + 10-minute pickup/handover buffer (not billed). D1 "
        "is the least-loaded of the two free drivers.",
    ]
    for text in bullets:
        story.append(Paragraph(text, styles["bullet"], bulletText="\u2022"))
    story.append(Spacer(1, 1))
    story.append(P(
        "The other menu views show the driver roster, a driver's chronological schedule, the ride board with "
        "full-detail lookup, the pricing rule sheet, cancellation (slot released) and duty-status changes. Invalid "
        "entries abort only the current action with a specific message, for example \"[!] Enter a valid 24-hour time "
        "between 00:00 and 23:59.\", and the menu continues. The built-in demo (menu 8) shows the remaining paths on "
        "an isolated dispatcher copy: off-peak base fare, morning peak with rain, a four-factor evening surge, both "
        "caps at once (R5), saturation and rejection (R7), cancellation of R6, and re-booking the freed driver D2 for "
        "R8. Final demo summary: 8 requests -> 6 assigned (active), 1 rejected, 1 cancelled.", styles["body"]))
    story.append(PageBreak())

    # ---------------- Page 3 ----------------
    story.append(P("5. Demo excerpts: price caps and conflict prevention", styles["h1"]))
    story.append(P(
        "Figures 2 and 3 are real excerpts from the built-in demo (<i>docs/samples/demo_session.txt</i>), starting at "
        "the surge-factor section; the base-fare rows appear directly above them in the full console output. The "
        "window title identifies the request.", styles["body"]))
    fig2_path = os.path.join(IMAGES, "fig2_demo_caps_r5.png")
    fig3_path = os.path.join(IMAGES, "fig3_demo_rejected_r7.png")
    story.append(figure(fig2_path, 466))
    story.append(P(
        "Figure 2 - R5 (Vikram Singh, 42 km, 18:50, Storm, 90-minute delay, 2 free drivers / 3 active requests): raw "
        "multiplier x3.6563 is clamped to x3.00 and the Rs. 2,136.00 surged fare is capped to Rs. 2,000.00 (saving "
        "Rs. 136.00). D1 is the least-loaded free driver.", styles["caption"]))
    story.append(figure(fig3_path, 466))
    story.append(P(
        "Figure 3 - R7 (Nikhil Jain, 18 km, 19:10, Rain): all on-duty drivers are busy in 19:10-19:56, so the ratio is "
        "0 free / 5 active = 0.00 (critical x1.85); raw x3.1913 is clamped to x3.00, the request is REJECTED and the "
        "quoted Rs. 984.00 is not charged. No driver slot is held.", styles["caption"]))

    story.append(P("6. How to run, verify and submit", styles["h1"]))
    story.append(P(
        "<b>Run and test:</b> JDK 17 or newer is required. On Windows run <i>build.bat</i>, <i>run.bat</i>, "
        "<i>test.bat</i> and <i>demo.bat</i>. Manually: <i>javac -encoding UTF-8 -d out -sourcepath src "
        "src\\com\\mindmatrix\\surge\\Main.java</i>, then <i>java -cp out com.mindmatrix.surge.Main</i>. The "
        "dependency-free self-test suite finishes with \"Checks run: 335, Checks failed: 0, RESULT: ALL TESTS PASSED\". "
        "Complete source, tests, sample transcripts and screenshots are in the repository; the portal-ready source "
        "ZIP is <i>dist/mindmatrix-task3-surge-pricing.zip</i>. A public GitHub repository is required for submission: "
        f"<font color='#b42318'><b>{GITHUB_LINK}</b></font> - publish the local repository, then replace this "
        "placeholder here and in README.md before uploading.", styles["small"]))
    return story


class NumberedCanvas(canvas.Canvas):
    def __init__(self, *args, **kwargs):
        super().__init__(*args, **kwargs)
        self._saved_page_states = []

    def showPage(self):
        self._saved_page_states.append(dict(self.__dict__))
        self._startPage()

    def save(self):
        page_count = len(self._saved_page_states)
        for state in self._saved_page_states:
            self.__dict__.update(state)
            self._footer(page_count)
            canvas.Canvas.showPage(self)
        canvas.Canvas.save(self)

    def _footer(self, page_count):
        self.saveState()
        self.setStrokeColor(HexColor("#c9d3df"))
        self.setLineWidth(0.5)
        self.line(MARGIN_X, 24, PAGE_W - MARGIN_X, 24)
        self.setFont("Helvetica", 7.0)
        self.setFillColor(HexColor("#6b7280"))
        self.drawString(MARGIN_X, 14.5,
                        "MindMatrix Task 3 - Dynamic Surge-Pricing and Slot Allocation Engine")
        self.drawRightString(PAGE_W - MARGIN_X, 14.5, f"Page {self._pageNumber} of {page_count}")
        self.restoreState()


def build_screenshots():
    os.makedirs(IMAGES, exist_ok=True)
    with open(os.path.join(SAMPLES, "manual_session.txt"), encoding="utf-8") as handle:
        manual = handle.read().splitlines()
    with open(os.path.join(SAMPLES, "demo_session.txt"), encoding="utf-8") as handle:
        demo = handle.read().splitlines()

    # Verify crop anchors so we never render the wrong lines silently.
    assert manual[99].strip().startswith("Rider name: Aarav Mehta"), manual[99]
    assert manual[141].strip().startswith("[OK] Ride R1 ASSIGNED"), manual[141]
    fig1 = manual[99:142]
    assert demo[198].strip() == "SURGE FACTORS", demo[198]
    assert demo[221].strip() == "at Rs. 2,000.", demo[221]
    fig2 = demo[198:222]
    assert demo[274].strip() == "SURGE FACTORS", demo[274]
    assert demo[296].strip() == "driver.", demo[296]
    fig3 = demo[274:297]

    sizes = []
    sizes.append(("fig1", render_terminal(
        fig1, "Interactive booking - java -cp out com.mindmatrix.surge.Main",
        os.path.join(IMAGES, "fig1_manual_booking.png"))))
    sizes.append(("fig2", render_terminal(
        fig2, "Built-in demo R5 - both caps (pricing explanation excerpt)",
        os.path.join(IMAGES, "fig2_demo_caps_r5.png"))))
    sizes.append(("fig3", render_terminal(
        fig3, "Built-in demo R7 - conflict prevention (pricing explanation excerpt)",
        os.path.join(IMAGES, "fig3_demo_rejected_r7.png"))))
    for name, (w, h) in sizes:
        print(f"{name}: {w}x{h}px, lines={len(fig1) if name == 'fig1' else (len(fig2) if name == 'fig2' else len(fig3))}")


def build_pdf():
    doc = BaseDocTemplate(
        REPORT,
        pagesize=A4,
        leftMargin=MARGIN_X,
        rightMargin=MARGIN_X,
        topMargin=TOP_MARGIN,
        bottomMargin=BOTTOM_MARGIN,
        title="Task 3 - Dynamic Surge-Pricing and Slot Allocation Engine",
        author="MindMatrix Task 3 submission",
        subject="Java console application - project documentation",
    )
    frame = Frame(MARGIN_X, BOTTOM_MARGIN, FRAME_W, PAGE_H - TOP_MARGIN - BOTTOM_MARGIN,
                  leftPadding=0, rightPadding=0, topPadding=0, bottomPadding=0, id="main")
    doc.addPageTemplates([PageTemplate(id="page", frames=[frame])])
    doc.build(build_story(), canvasmaker=NumberedCanvas)


if __name__ == "__main__":
    build_screenshots()
    build_pdf()
    print("wrote", REPORT)
