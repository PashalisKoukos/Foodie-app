"""Generate the order-creation animation. Requires Pillow."""

from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

OUT = Path(__file__).with_name("architecture-flow.gif")
W, H = 1200, 560
BG, CARD, INK = "#101827", "#1c2a3e", "#f0f5ff"
MUTED, LINE, ACTIVE = "#a9bad0", "#45556d", "#55d9b5"


def font(size, bold=False):
    """Use a readable local font, with a portable fallback."""
    for path in (
        Path("C:/Windows/Fonts") / ("segoeuib.ttf" if bold else "segoeui.ttf"),
        Path("/usr/share/fonts/truetype/dejavu") / ("DejaVuSans-Bold.ttf" if bold else "DejaVuSans.ttf"),
    ):
        if path.exists():
            return ImageFont.truetype(str(path), size)
    return ImageFont.load_default(size=size)


TITLE, NAME, SMALL = font(30, True), font(21, True), font(15)
NODES = {
    "user": (30, 180, 225, 270, "Customer", "Submit an order"),
    "foodie": (310, 180, 540, 270, "Foodie", "Validate and save"),
    "db": (840, 180, 1165, 270, "PostgreSQL", "Order + item transaction"),
    "broker": (310, 365, 540, 455, "RabbitMQ", "Order SMS queue"),
    "noc": (660, 365, 890, 455, "HUANOC", "Consume notification"),
    "provider": (970, 365, 1170, 455, "SMS provider", "Routee / mock"),
}
EDGES = [
    ([(225, 225), (310, 225)], "HTTP", (267, 202)),
    ([(540, 225), (840, 225)], "JDBC", (690, 202)),
    ([(425, 270), (425, 365)], "Publish after commit", (530, 320)),
    ([(540, 410), (660, 410)], "AMQP", (600, 387)),
    ([(890, 410), (970, 410)], "SMS", (930, 387)),
]
STEPS = [
    ("Overview", "A customer creates an order and requests a confirmation notification.", set()),
    ("01 / Submit", "The customer submits a pickup or delivery order to Foodie.", {0}),
    ("02 / Validate and store", "Foodie checks business rules and writes the order and items.", {0, 1}),
    ("03 / Commit", "PostgreSQL commits the local transaction before publication.", {1}),
    ("04 / Publish", "Foodie publishes the order SMS message with a correlation ID.", {2}),
    ("05 / Consume", "HUANOC receives the message from RabbitMQ.", {3}),
    ("06 / Notify", "HUANOC attempts SMS delivery. Failures follow the retry policy.", {3, 4}),
]


def centered(draw, xy, text, face, color):
    draw.text(xy, text, font=face, fill=color, anchor="mm")


def frame(index):
    title, description, active = STEPS[index]
    image = Image.new("RGB", (W, H), BG)
    draw = ImageDraw.Draw(image)
    draw.text((30, 15), "FOODIE / ORDER CREATION FLOW", font=TITLE, fill=INK)
    draw.text((30, 57), "Triggered when a customer submits a new order", font=SMALL, fill=MUTED)
    draw.text((1170, 29), f"{index + 1:02d} / {len(STEPS):02d}", font=SMALL, fill=MUTED, anchor="rm")
    for number, (points, label, label_xy) in enumerate(EDGES):
        color = ACTIVE if number in active else LINE
        draw.line(points, fill=color, width=4 if number in active else 2)
        x, y = points[-1]
        px, py = points[-2]
        dx, dy = (x > px) - (x < px), (y > py) - (y < py)
        draw.polygon([(x, y), (x - 11 * dx + 5 * dy, y - 11 * dy - 5 * dx),
                      (x - 11 * dx - 5 * dy, y - 11 * dy + 5 * dx)], fill=color)
        centered(draw, label_xy, label, SMALL, ACTIVE if number in active else MUTED)
    # Highlight endpoints by their actual connections, independently of layout.
    endpoints = [("user", "foodie"), ("foodie", "db"), ("foodie", "broker"),
                 ("broker", "noc"), ("noc", "provider")]
    hot = {node for number in active for node in endpoints[number]}
    for key, (x1, y1, x2, y2, name, detail) in NODES.items():
        draw.rounded_rectangle((x1, y1, x2, y2), 14, fill=CARD,
                               outline=ACTIVE if key in hot else LINE, width=3 if key in hot else 2)
        centered(draw, ((x1 + x2) // 2, (y1 + y2) // 2 - 12), name, NAME, INK)
        centered(draw, ((x1 + x2) // 2, (y1 + y2) // 2 + 17), detail, SMALL, MUTED)
    draw.line((30, 480, 1170, 480), fill=LINE, width=2)
    draw.text((30, 488), title, font=NAME, fill=ACTIVE)
    draw.text((30, 520), description, font=SMALL, fill=INK)
    return image


if __name__ == "__main__":
    frames = [frame(i).quantize(colors=128) for i in range(len(STEPS))]
    frames[0].save(OUT, save_all=True, append_images=frames[1:], duration=2300,
                   loop=0, disposal=2, optimize=False)
    print(OUT)
