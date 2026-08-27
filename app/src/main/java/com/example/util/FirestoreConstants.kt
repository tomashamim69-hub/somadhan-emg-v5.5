package com.example.util

val FIRESTORE_COLLECTIONS = listOf(
    "users",
    "problems",
    "bids",
    "withdrawals",
    "escrow",
    "chat_messages",
    "ratings",
    "audit_logs",
    "categories",
    "faqs",
    "reputation_events",
    "additional_charges"
)

val COLLECTION_BANG_NAMES = mapOf(
    "users" to "ব্যবহারকারীগণ (Users)",
    "problems" to "সমস্যাসমূহ (Problems)",
    "bids" to "বিডসমূহ (Bids)",
    "withdrawals" to "উত্তোলনসমূহ (Withdrawals)",
    "escrow" to "এসক্রো ট্রানজ্যাকশন (Escrow)",
    "chat_messages" to "বার্তাগুলো (Messages)",
    "ratings" to "রেটিং ও রিভিউ (Ratings)",
    "audit_logs" to "অডিট লগ (Audit Logs)",
    "categories" to "ক্যাটেগরি (Categories)",
    "faqs" to "এফএকিউ (FAQs)",
    "reputation_events" to "রেপুটেশন হিস্ট্রি (Reputation)",
    "additional_charges" to "অতিরিক্ত চার্জ (Charges)"
)
