package com.nagayasuu.orgmobile.data.note

private val kyoto = Note(
    id = "kyoto",
    title = "Spring Workation in Kyoto",
    tags = listOf("Work", "Travel", "Ideas"),
    paragraphs = listOf(
        "Set aside mornings for deep work at the hotel. Spend the " +
            "afternoons visiting the cafes and shrines I bookmarked.",
        "On the first day, grab a quick lunch at a coffee stand near " +
            "Karasuma Oike before the early afternoon meeting.",
        "Check how fast the Wi-Fi is and whether there are " +
            "outlets near the desks.",
    ),
    checklistTitle = "Packing & Prep",
    items = listOf(
        CheckItem(
            id = "train", label = "Book Shinkansen tickets through SmartEX",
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
        "Things to Do",
        listOf(
            "Visit the machiya cafe near Nijo Castle (opens at 8 AM)",
            "Spend an evening reading by the Kamo River",
            "Pick up mame daifuku in Demachiyanagi on the last day",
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
            "Pick up croissants from the corner bakery on Saturday morning.",
        ),
    ),
    kyoto,
    Note(
        id = "sync",
        title = "Weekly Sync Agenda",
        tags = listOf("Work"),
        listOf(
            "Confirm next month's schedule and go over who's responsible " +
                "for what on the new project.",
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
            CheckItem(id = "invoice", label = "Send the invoice as a PDF"),
        ),
    ),
    Note(
        id = "coffee",
        title = "Coffee Bean Notes",
        tags = listOf("Ideas"),
        listOf(
            "Ethiopian Yirgacheffe, medium roast. Use water at about 90°C " +
                "and pour slowly to bring out the aroma.",
        ),
    ),
    Note(
        id = "packing",
        title = "Weekend Trip Packing List",
        tags = listOf("Travel"),
        listOf("Power bank, compact umbrella, insurance card, daily meds"),
        pinned = true,
    ),
    Note(
        id = "books",
        title = "Books to Read This Month",
        tags = listOf("Ideas"),
        listOf(
            "Two books I reserved are ready to pick up at the library. " +
                "Spend a few hours reading at a cafe this weekend.",
        ),
        pinned = true,
    ),
)
