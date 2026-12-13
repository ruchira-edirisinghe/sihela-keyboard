"""The emoji keyboard's groups and order: the eight groups of the iPhone and WhatsApp emoji
keyboards, rather than Unicode's nine.

People know where to look in WhatsApp: hearts are in Symbols, clothes and bags are at the end of
Smileys & People, sports people and instruments are in Activity, the weather is in Animals &
Nature, and cars come before buildings. Unicode files these elsewhere (hearts with the smileys,
clothes in Objects, the weather in Travel), which made the tabs hard to search.

Each group is a list of pieces, emitted in order:
  "sg:<subgroup>"  the rest of a Unicode subgroup (from emoji-test.txt), in Unicode's order
  any other text   these emoji, in this order (written with or without U+FE0F)
An emoji listed explicitly is taken out of its Unicode subgroup, so every emoji is placed once.
Emoji in no piece at all (new in a later Unicode version) go to the end of the group they
belong to by [FALLBACK]. Flags are sorted by country name, as WhatsApp does.
"""

FACES_A = (
    "😀😃😄😁😆🥹😅😂🤣🥲☺️😊😇🙂🙃😉😌😍🥰😘😗😙😚😋😛😝😜🤪🤨🧐🤓😎🥸🤩🥳🙂‍↕️😏😒🙂‍↔️😞😔😟😕🙁☹️😣😖😫😩🥺😢😭"
    "😮‍💨😤😠😡🤬🤯😳🥵🥶😱😨😰😥😓🫣🤗🫡🤔🫢🤭🤫🤥😶😶‍🌫️😐🫤😑😬🫨🫠🙄😯😦😧😮😲🥱🫩😴🤤😪😵😵‍💫🫥🤐🥴🤢🤮🤧😷🤒🤕🤑🤠"
)
FACES_B = "😈👿👹👺🤡💩👻💀☠️👽👾🤖🎃"
HANDS = (
    "👋🤚🖐️✋🖖👌🤌🤏✌️🤞🫰🤟🤘🤙🫵🫱🫲🫸🫷🫳🫴👈👉👆🖕👇☝️👍👎🫹🫺✊👊🤛🤜👏🫶🙌👐🤲🤝🙏✍️💅🤳💪🦾🦵🦿🦶👣👂🦻👃🫀🫁🧠🦷"
    "👀👁️👅👄🫦💋"
)
CLOTHES = (
    "🧶🧵🪡🪢🧥🥼🦺👚👕👖🩲🩳👔👗👙🩱👘🥻🩴🥿👠👡👢👞👟🥾🧦🧤🧣🎩🧢👒🎓⛑️🪖👑💍👝👛👜💼🎒🧳👓🕶️🥽🌂"
)
ANIMALS = (
    "🐶🐱🐭🐹🐰🦊🐻🐼🐻‍❄️🐨🐯🦁🐮🐷🐽🐸🐵🙈🙉🙊🐒🐔🐧🐦🐦‍⬛🐤🐣🐥🪿🦆🦅🦉🦇🐺🐗🐴🦄🫎🐝🪱🐛🦋🐌🐞🐜🪰🪲🪳🦟🦗🕷️🕸️🦂🫌"
    "🐢🐍🦎🦖🦕🐙🦑🪼🦐🦞🦀🐡🐠🐟🐬🐳🐋🦈🫍🦭🐊🐅🐆🦓🦍🦧🦣🐘🦛🦏🐪🐫🦒🦘🦬🐃🐂🐄🫏🐎🐖🐏🐑🦙🐐🦌🐕🐩🦮🐕‍🦺🐈🐈‍⬛"
    "🪶🪽🐓🦃🦤🦚🦜🦢🦩🕊️🐇🦝🦨🦡🦫🦦🦥🐁🐀🐿️🦔🐾🐉🐲🐦‍🔥🫈"
)
PLANTS = "🌵🎄🌲🌳🌴🪾🪵🌱🌿☘️🍀🎍🪴🎋🍃🍂🍁🪺🪹🍄🍄‍🟫🐚🪸🪨🌾💐🌷🌹🥀🪻🪷🌺🌸🌼🌻"
SKY = (
    "🌞🌝🌛🌜🌚🌕🌖🌗🌘🌑🌒🌓🌔🌙🌎🌍🌏🪐💫⭐🌟✨⚡☄️💥🔥🌪️🌈☀️🌤️⛅🌥️☁️🌦️🌧️⛈️🌩️🌨️❄️☃️⛄🌬️💨💧💦🫧☔☂️🌊🌫️🫯🛘"
)
FOOD = (
    "🍏🍎🍐🍊🍋🍋‍🟩🍌🍉🍇🍓🫐🍈🍒🍑🥭🍍🥥🥝🍅🍆🥑🫛🥦🥬🥒🌶️🫑🌽🥕🫒🧄🧅🫝🥔🫜🍠🫚🥐🥯🍞🥖🥨🧀🥚🍳🧈🥞🧇🥓🥩🍗🍖🦴"
    "🌭🍔🍟🍕🫓🥪🥙🧆🌮🌯🫔🥗🥘🫕🥫🍝🍜🍲🍛🍣🍱🥟🦪🍤🍙🍚🍘🍥🥠🥮🍢🍡🍧🍨🍦🥧🧁🍰🎂🍮🍭🍬🍫🍿🍩🍪🌰🥜🫘🍯"
    "🥛🍼🫖☕🍵🧃🥤🧋🫙🍶🍺🍻🥂🍷🫗🥃🍸🍹🧉🍾🧊🥄🍴🍽️🥣🥡🥢🧂"
)
SPORT = (
    "⚽🏀🏈⚾🥎🎾🏐🏉🥏🎱🪀🏓🏸🏒🏑🥍🏏🪃🥅⛳🪁🛝🏹🎣🤿🥊🥋🎽🛹🛼🛷⛸️🥌🎿⛷️🏂🪂"
    # People doing sports: woman, person, man, side by side.
    "🏋️‍♀️🏋️🏋️‍♂️🤼‍♀️🤼🤼‍♂️🤸‍♀️🤸🤸‍♂️⛹️‍♀️⛹️⛹️‍♂️🤺🤾‍♀️🤾🤾‍♂️🏌️‍♀️🏌️🏌️‍♂️🏇🧘‍♀️🧘🧘‍♂️🏄‍♀️🏄🏄‍♂️🏊‍♀️🏊🏊‍♂️"
    "🤽‍♀️🤽🤽‍♂️🚣‍♀️🚣🚣‍♂️🧗‍♀️🧗🧗‍♂️🚵‍♀️🚵🚵‍♂️🚴‍♀️🚴🚴‍♂️"
)
ARTS = "🏆🥇🥈🥉🏅🎖️🏵️🎗️🎫🎟️🎪🤹‍♀️🤹🤹‍♂️🎭🩰🎨🫟🎬🎤🎧🎼🎹🪇🥁🪘🎷🎺🪊🪗🎸🪕🪉🎻🪈🎲♟️🎯🎳🎮🎰🧩"
VEHICLES = (
    "🚗🚕🚙🚌🚎🏎️🚓🚑🚒🚐🛻🚚🚛🚜🦯🦽🦼🩼🛴🚲🛵🏍️🛺🛞🚨🚔🚍🚘🚖🚡🚠🚟🚃🚋🚞🚝🚄🚅🚈🚂🚆🚇🚊🚉"
    "✈️🛫🛬🛩️💺🛰️🚀🛸🚁🛶⛵🚤🛥️🛳️⛴️🚢🛟⚓🪝⛽🚧🚦🚥🚏"
)
PLACES = (
    "🗺️🗿🗽🗼🏰🏯🏟️🎡🎢🎠⛲⛱️🏖️🏝️🏜️🌋⛰️🏔️🗻🏕️⛺🛖🏠🏡🏘️🏚️🏗️🏭🏢🏬🏣🏤🏥🏦🏨🏪🏫🏩💒🏛️⛪🕌🕍🛕🕋⛩️"
    "🛤️🛣️🗾🎑🏞️🌅🌄🌠🎇🎆🌇🌆🏙️🌃🌌🌉🌁"
)
OBJECTS = (
    "⌚📱📲💻⌨️🖥️🖨️🖱️🖲️🕹️🗜️💽💾💿📀📼📷📸📹🎥📽️🎞️📞☎️📟📠📺📻🎙️🎚️🎛️🧭⏱️⏲️⏰🕰️⌛⏳📡🔋🪫🔌💡🔦🕯️🪔🧯🛢️"
    "💸💵💴💶💷🪙💰💳🪪💎⚖️🪜🧰🪛🔧🔨⚒️🛠️⛏️🪚🔩⚙️🪤🧱⛓️⛓️‍💥🧲🔫💣🧨🪓🔪🗡️⚔️🛡️🚬⚰️🪦⚱️🏺🔮📿🧿🪬💈⚗️🔭🔬🕳️"
    "🩻🩹🩺💊💉🩸🧬🦠🧫🧪🌡️🧹🪠🧺🧻🚽🚰🚿🛁🛀🧼🪥🪒🧽🪣🧴🪮🛎️🔑🗝️🚪🪑🛋️🛏️🛌🧸🪆🖼️🪞🪟🛍️🛒🎁🎈🎏🎀🪄🪅🎊🎉🎎🪭🏮🎐🪩🧧"
    "✉️📩📨📧💌📥📤📦🏷️🪧📪📫📬📭📮📯📜📃📄📑🧾📊📈📉🗒️🗓️📆📅🗑️📇🗃️🗳️🗄️📋📁📂🗂️🗞️📰📓📔📒📕📗📘📙📚📖🔖🧷🔗📎🖇️"
    "📐📏🧮📌📍✂️🖊️🖋️✒️🖌️🖍️📝✏️🔍🔎🔏🔐🔒🔓"
)
SYMBOLS = (
    "🩷❤️🧡💛💚🩵💙💜🖤🩶🤍🤎💔❤️‍🔥❤️‍🩹❣️💕💞💓💗💖💘💝💟☮️✝️☪️🕉️☸️🪯✡️🔯🕎☯️☦️🛐⛎♈♉♊♋♌♍♎♏♐♑♒♓"
    "🆔⚛️🉑☢️☣️📴📳🈶🈚🈸🈺🈷️✴️🆚💮🉐㊙️㊗️🈴🈵🈹🈲🅰️🅱️🆎🆑🅾️🆘❌⭕🛑⛔📛🚫💯💢♨️🚷🚯🚳🚱🔞📵🚭❗❕❓❔‼️⁉️🔅🔆"
    "〽️⚠️🚸🔱⚜️🔰♻️✅🈯💹❇️✳️❎🌐💠Ⓜ️🌀💤🏧🚾♿🅿️🛗🈳🈂️🛂🛃🛄🛅🛜🚹🚺🚼⚧️🚻🚮🎦📶🈁🔣ℹ️🔤🔡🔠🆖🆗🆙🆒🆕🆓"
    "0️⃣1️⃣2️⃣3️⃣4️⃣5️⃣6️⃣7️⃣8️⃣9️⃣🔟🔢#️⃣*️⃣⏏️▶️⏸️⏯️⏹️⏺️⏭️⏮️⏩⏪⏫⏬◀️🔼🔽➡️⬅️⬆️⬇️↗️↘️↙️↖️↕️↔️↪️↩️⤴️⤵️🔀🔁🔂🔄🔃"
    "🎵🎶➕➖➗✖️🟰♾️💲💱™️©️®️〰️➰➿🔚🔙🔛🔝🔜✔️☑️🔘🔴🟠🟡🟢🔵🟣⚫⚪🟤🔺🔻🔸🔹🔶🔷🔳🔲▪️▫️◾◽◼️◻️"
    "🟥🟧🟨🟩🟦🟪⬛⬜🟫🔈🔇🔉🔊🔔🔕📣📢👁️‍🗨️💬💭🗯️🗨️♠️♣️♥️♦️🃏🎴🀄"
    "🕐🕑🕒🕓🕔🕕🕖🕗🕘🕙🕚🕛🕜🕝🕞🕟🕠🕡🕢🕣🕤🕥🕦🕧"
)

LAYOUT = [
    ("Smileys & People", [
        FACES_A,
        "sg:face-smiling", "sg:face-affection", "sg:face-tongue", "sg:face-hand", "sg:face-neutral-skeptical",
        "sg:face-sleepy", "sg:face-unwell", "sg:face-hat", "sg:face-glasses", "sg:face-concerned",
        "sg:face-negative", "sg:face-costume",
        FACES_B, "sg:cat-face",
        HANDS, "sg:hand-fingers-open", "sg:hand-fingers-partial", "sg:hand-single-finger", "sg:hand-fingers-closed",
        "sg:hands", "sg:hand-prop", "sg:body-parts",
        "sg:person", "sg:person-gesture", "sg:person-role", "sg:person-fantasy", "sg:person-activity",
        "sg:family", "sg:person-symbol",
        CLOTHES, "sg:clothing",
    ]),
    ("Animals & Nature", [
        ANIMALS, "sg:monkey-face", "sg:animal-mammal", "sg:animal-bird", "sg:animal-amphibian", "sg:animal-reptile",
        "sg:animal-marine", "sg:animal-bug",
        PLANTS, "sg:plant-flower", "sg:plant-other",
        SKY, "sg:sky & weather",
    ]),
    ("Food & Drink", [
        FOOD, "sg:food-fruit", "sg:food-vegetable", "sg:food-prepared", "sg:food-asian", "sg:food-sweet", "sg:drink",
        "sg:dishware",
    ]),
    ("Activity", [SPORT, "sg:sport", "sg:person-sport", ARTS, "sg:award-medal", "sg:musical-instrument", "sg:game"]),
    ("Travel & Places", [
        VEHICLES, "sg:transport-ground", "sg:transport-air", "sg:transport-water",
        PLACES, "sg:place-map", "sg:place-geographic", "sg:place-building", "sg:place-religious", "sg:place-other",
    ]),
    ("Objects", [
        OBJECTS, "sg:phone", "sg:computer", "sg:light & video", "sg:money", "sg:tool", "sg:science", "sg:medical",
        "sg:household", "sg:other-object", "sg:event", "sg:mail", "sg:book-paper", "sg:office", "sg:writing",
        "sg:lock", "sg:hotel", "sg:arts & crafts", "sg:person-resting", "sg:time",
    ]),
    ("Symbols", [
        SYMBOLS, "sg:heart", "sg:emotion", "sg:religion", "sg:zodiac", "sg:alphanum", "sg:warning", "sg:other-symbol",
        "sg:transport-sign", "sg:gender", "sg:keycap", "sg:av-symbol", "sg:arrow", "sg:music", "sg:math",
        "sg:currency", "sg:punctuation", "sg:geometric", "sg:sound",
    ]),
    ("Flags", ["🏳️🏴🏴‍☠️🏁🚩🏳️‍🌈🏳️‍⚧️🇺🇳", "sg:flag", "flags-by-name"]),
]

# Where an emoji from a Unicode group goes if no piece names it (new emoji in a later version).
FALLBACK = {
    "Smileys & Emotion": "Smileys & People", "People & Body": "Smileys & People",
    "Animals & Nature": "Animals & Nature", "Food & Drink": "Food & Drink", "Activities": "Activity",
    "Travel & Places": "Travel & Places", "Objects": "Objects", "Symbols": "Symbols", "Flags": "Flags",
}
