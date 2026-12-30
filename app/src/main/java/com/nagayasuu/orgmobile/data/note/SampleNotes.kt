package com.nagayasuu.orgmobile.data.note

private val kyoto = Note(
    id = "kyoto",
    title = "Spring Kyoto Workation",
    tags = listOf("Work", "Travel", "Ideas"),
    paragraphs = listOf(
        "Focus on deep work at the hotel workspace in the morning, then " +
            "spend the afternoon exploring cafes and shrines on my saved list.",
        "On day one, grab a quick lunch at a coffee stand near Karasuma " +
            "Oike before joining the early afternoon sync.",
        "Check Wi-Fi speed and power outlet availability ahead of time.",
    ),
    checklistTitle = "Packing & Prep",
    items = listOf(
        CheckItem(
            id = "train", label = "Book Shinkansen via SmartEX",
            checked = true,
        ),
        CheckItem(
            id = "hotel", label = "Confirm early hotel check-in",
            checked = true,
        ),
        CheckItem(id = "power", label = "Power bank & USB-C cable"),
        CheckItem(id = "audio", label = "Noise-canceling earbuds"),
    ),
    bullets = BulletList(
        "Places to Visit",
        listOf(
            "Machiya cafe near Nijo Castle (opens 8 AM)",
            "Evening reading by the Kamogawa River",
            "Mame-daifuku at Demachiyanagi (for the last day)",
        ),
    ),
)

internal val sampleNotes = listOf(
    Note(
        id = "grocery",
        title = "Grocery Run",
        tags = listOf("Shopping"),
        items = listOf(
            CheckItem(id = "milk", label = "Low-fat milk"),
            CheckItem(id = "bread", label = "Sourdough loaf"),
            CheckItem(
                id = "eggs", label = "Eggs (1 carton)",
                checked = true,
            ),
        ),
    ),
    Note(
        id = "bakery",
        title = null,
        tags = listOf("Shopping"),
        paragraphs = listOf(
            "Croissants from the corner bakery — pick up Saturday morning.",
        ),
    ),
    kyoto,
    Note(
        id = "sync",
        title = "Weekly Sync Agenda",
        tags = listOf("Work"),
        listOf(
            "Confirm next month's timeline and share ownership " +
                "assignments for the new project.",
        ),
    ),
    Note(
        id = "admin",
        title = "End-of-Month Admin",
        tags = listOf("Work"),
        items = listOf(
            CheckItem(
                id = "receipts", label = "Sort expense receipts",
                checked = true,
            ),
            CheckItem(id = "invoice", label = "Send invoice PDF"),
        ),
    ),
    Note(
        id = "coffee",
        title = "Coffee Bean Notes",
        tags = listOf("Ideas"),
        listOf(
            "Ethiopia Yirgacheffe, medium roast. Pour slowly at around " +
                "90°C to bring out the aroma.",
        ),
    ),
    Note(
        id = "packing",
        title = "Weekend Trip Packing",
        tags = listOf("Travel"),
        listOf("Power bank, compact umbrella, insurance card, daily meds"),
        pinned = true,
    ),
    Note(
        id = "books",
        title = "Books to Read This Month",
        tags = listOf("Ideas"),
        listOf(
            "Two holds ready at the library. Read slowly at a weekend cafe.",
        ),
        pinned = true,
    ),
)
