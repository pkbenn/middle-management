"""Former employee notes: written books left on lecterns around the tower.

Writes the page text into en_us.json (middlemanagement.note.<id>.<page>) and the note list into
src/main/java/com/middlemanagement/worldgen/EmployeeNotes.java (between the GENERATED markers).
Run from the repo root: python3 tools/notes.py
Rules: never name another mod; keep each page under about 230 characters; titles at most 32 characters.
"""
import json, collections, re

NOTES = [
    ("desk_14", "To Whoever Gets Desk 14", "Marjorie, Accounts", [
        "The bottom drawer sticks. Kick it, gently. The plant is called Gerald. He likes water on Tuesdays.\n\nI was promoted today, to the Home Office. Everyone says I'll love it there.",
        "Please look after Gerald.\n\nIf you find my reading glasses, keep them. They tell me I won't need them where I'm going.\n\n- M."]),
    ("lunch", "LUNCH POLICY", "R.", [
        "To whoever keeps eating my Goop Pie from the break room:\n\nI have written my name on it. In marker. Twice. It is not a communal pie.\n\n- R.",
        "It was delicious.\n\n- Management"]),
    ("day_one", "Day 1", "Theo, Logistics", [
        "First day! The terminal asked what I'd miss most about home if it were gone. Funny question for a job interview. I said my mum's bread.\n\nI got the job.",
        "Day 40.\n\nCan't remember what the bread tasted like.\n\nProbably not important."]),
    ("fern", "Re: The Fern", "Priya, Facilities", [
        "I have watered the fern by the water cooler every day for two years. It has never grown. It has never died. I measured it. Same height, to the pixel.",
        "I am starting to think it is watering me."]),
    ("meeting", "Meeting Notes", "Gus, Sales", [
        "AGENDA\n1. Quarterly numbers\n2. Who keeps moving the meeting room chairs\n3. Noises in the stairwell\n\nACTION ITEMS\n- Gus to buy a new chair\n- Nobody to go in the stairwell"]),
    ("retirement", "Retirement Speech (Draft)", "Walt, Security", [
        "Forty years. Well, it felt like forty. The calendar says three. Time works differently here, they told me on day one, and I laughed.",
        "I'd like to thank the guards. They never once said a word to me, and they never once let me down.\n\nP.S. Does anyone know where retired staff actually go? Asking for me."]),
    ("vending", "Form 27-C", "Linda, HR", [
        "The vending machine took my goop and gave me Mystery Meat. I pressed B4 for gummies. There is no B4. There has never been a B4.",
        "I have filed Form 27-C. Form 27-C does not exist either, but it felt good to file it."]),
    ("dear_mia", "Dear Mia", "Dad", [
        "Daddy is working very hard at the new office. It is tall and white and there is free lunch every day. The people are nice. They ask a lot of questions about where we come from, but that's just how offices are.",
        "I'll be home soon. Love, Dad.\n\n\nMia, I tried to come home this weekend. The road wasn't where I left it. I'll try again next week. I promise."]),
    ("learned", "Things I've Learned", "Ola, Biodiversity", [
        "1. Spiders hate rain more than you'd think.\n2. Creepers can't hear you if you whisper. (Not true. Do not test.)\n3. Zombies have favourite colours.",
        "4. The company already knew all of this. It just wanted to see whether I'd find out."]),
    ("ships", "Ship 7", "Ken, Dock Crew", [
        "Ship 7 left the dock full of samples. It came back an hour later full of crates I'd never seen. Machines. Weapons, maybe. Very shiny.",
        "The manifest said RETURNS FROM THE FIELD.\n\nWhich field? We don't have any fields."]),
    ("santa", "Secret Santa", "Bev, Accounts", [
        "I drew the guard on floor 2. What do you get a man who stands perfectly still and never eats?\n\nI got him a scarf.",
        "The next morning every guard in the building was wearing one.\n\nI don't know how to feel about that."]),
    ("review", "Performance Review", "Dale", [
        "STRENGTHS: Punctual. Thorough. Excellent scanner.\nWEAKNESSES: Asks 'why' too often.\nGOALS: Ask 'why' less.\n\nEmployee signature: Dale\nManager signature:\nManager name:",
        "Does anyone know who my manager is?"]),
    ("coffee", "Coffee", "Ines, IT", [
        "The coffee here is the best I've ever had. I asked where they source it. They said 'a very nice place, before.'\n\nBefore what?\n\nI've stopped asking. I'm on my fourth cup."]),
    ("founder", "Notes on the Founder", "unsigned", [
        "Nobody has met the Founder. Everybody has a story. Raj says his eyes are white all the way through. Bev says he's very tall.",
        "Walt says he's been here longer than the building, longer than the world, which is silly.\n\nWalt retired last week."]),
    ("gratitude", "Gratitude Journal", "Pat, Reception", [
        "Grateful for:\n1. Free goop\n2. The view from floor 9\n3. Nobody has ever been fired here. Not once. Not one person.",
        "When people leave, they're transferred. It's so nice that everyone gets promoted."]),
    ("lost_found", "Lost and Found", "Facilities", [
        "Found on floor 4: one umbrella, one sandwich (do not eat), one compass that points at the hiring terminal no matter where you stand.",
        "If yours, please collect from Facilities.\n\nPlease do collect the compass."]),
    ("new_hire", "For the New Hire", "Rosa, Senior Manager", [
        "You'll be fine. Do your tasks. Don't fight the board. Eat the goop, it's honestly good. Make friends with the villagers. The company wants you to, and you'll want to anyway.",
        "Then one day you'll look at a map and notice how much of it is ours. That's the job.\n\nBe kind to them anyway. That part's up to you."]),
    ("fire_drill", "Fire Drill Results", "Safety Officer", [
        "Evacuation time: 4 minutes.\n\nThe guards did not evacuate. When asked why, the guards said nothing.",
        "When the alarm stopped, the guards were standing exactly where the fire would have been.\n\nRecommendation: more drills? Fewer drills?"]),
    ("haiku", "Haiku", "Jun, Copy Room", [
        "Printer jams again.\nThe paper comes out warm, blank,\nexcept for my name.",
        "Goop, white as the moon.\nI did not know I was hungry\nuntil I was here."]),
    ("maps", "The Map Room", "Ade, Cartography", [
        "They gave me maps to check. Mountains, rivers, villages, all labelled, all very accurate. Some were of places I've never heard of.",
        "One was of my hometown.\n\nIt was stamped COMPLETE."]),
    ("birthday", "Birthday Card", "Everyone", [
        "Happy birthday, Kev!! - Deb\nHBD - Gus\nMany happy returns! - Linda\n:) - Theo\nCake in the break room at 3! - HR",
        "Kev, where did you go?\n- Deb"]),
    ("stairwell", "Stairwell", "Nadia, Floor Warden", [
        "I counted the landings on the way down. I counted them again on the way up. Different numbers.",
        "I have decided I am bad at counting. I am taking the Desk Pad from now on."]),
    ("ooo", "Out of Office", "Marcus", [
        "I am out of the office with limited access to email. I will return on (date unknown).\n\nFor urgent matters, contact my manager. For very urgent matters, contact the Home Office.",
        "For matters that are already decided, do nothing.\n\nThey are already decided."]),
    ("interview", "What the Interview Asked", "Clara, Operations", [
        "Where are you from? What do your people eat? What are they afraid of? Who leads them? How long would it take to",
        "I thought it was a personality quiz.\n\nI scored IDEAL CANDIDATE."]),
    ("sticky", "Sticky Note", "Benny", [
        "Remember:\n1. Feed fish\n2. Call mum\n3. You are not from here\n4. Feed fish"]),
    ("thank_you", "Thank You", "Hollis, Night Shift", [
        "To the cafeteria team: thank you. I came here with nothing. My town had a bad year, then a worse one, and then it didn't have years at all.",
        "You fed me every day and never asked for anything back. They say goop is what the world is made of. So in a way, I'm eating home.\n\nIs that strange?"]),
    ("suggestions", "Suggestion Box", "Anonymous", [
        "Suggestion: windows that open.\nSuggestion: a clock that shows the same time as the other clocks.\nSuggestion: tell us what the Synthesizer is actually made from.",
        "RESPONSE FROM MANAGEMENT\n\nThank you for your suggestions! They have been noted."]),
    ("pike", "Lab Notes, Page 41", "Dr. Pike", [
        "Subject's suit held up well against the large flying creature. Recommend mass production.\n\nNote to self: stop calling them subjects. They are volunteers.",
        "Note to self: stop leaving notes where volunteers can find them."]),
    ("stars", "Night Shift Observation", "unsigned", [
        "If you're reading this, you've been here a while. You've noticed. There's one star fewer in the sky every month.",
        "Don't worry. The company says the stars are being relocated somewhere they'll be appreciated."]),
    ("treeline", "The Treeline", "unsigned", [
        "Saw someone standing at the edge of the trees last night. Didn't move. Didn't blink. When I looked back he was gone, and every guard was facing that way.",
        "In the morning the memo said:\n\n'The Founder thanks you for your hard work.'"]),
    # Round 12: Brian, Steven and the Home Office, a little at a time.
    ("brian_visit", "Visit from the Home Office", "Deb, Accounts", [
        "Brian from the Home Office came by today. Lovely man. Brought a cake. He knew my name, my husband's name and the street I grew up on.\n\nI've never told anyone here the name of that street.",
        "He asked which of my children was the oldest. Just making conversation.\n\nHe wrote the answer down."]),
    ("steven", "Re: Stairwell Graffiti", "Facilities", [
        "Someone has painted STEVEN on the wall of the east stairwell. We painted over it.\n\nThe next morning it was back, bigger. We painted over it again.",
        "It is now on every landing.\n\nWe have been told there is no budget for more paint, and that nobody is to say that name in a meeting again."]),
    ("nineteen", "The Toast", "Theo, Logistics", [
        "The old-timers from the Home Office have a toast. They lift their coffee and say \"nineteen.\" Everyone drinks. Nobody smiles.",
        "I asked Hal what it meant.\n\nHe said, \"Out of every hundred,\" and went back to work."]),
    ("warmly", "Archive Request", "Ruth, Records", [
        "I went through the memo archive. Every letter from the Home Office is signed \"Warmly.\" Every one, going back further than the archive should go.",
        "The paper is always warm, too, like it just came out of an oven.\n\nOr somewhere hotter."]),
    ("torches", "FACILITIES NOTICE", "Facilities", [
        "Do NOT remove torches from company grounds, or from anywhere an employee has placed one.\n\nDo not ask why.",
        "The torches are counted."]),
    ("policy_93", "Policy 9.3", "Human Resources", [
        "Employees may not break a Nether portal while someone is on the other side.\n\nNot as a prank. Not as a joke.",
        "ESPECIALLY not as a joke.\n\n(This is the only policy the Home Office has ever asked us to print twice.)"]),
    ("census", "Census Form, Village 6", "Ola, Biodiversity", [
        "How many people live here?\nWhat do they grow?\nHow much can they spare?\nWho would they miss most?",
        "The last question is optional.\n\nNobody ever skips it. I think that's why it's there."]),
    ("numbers", "Overheard in the Mailroom", "Kip, Mailroom", [
        "Heard the Home Office numbers its worlds instead of naming them. Ours doesn't have a number yet.",
        "Ruth says that's a good sign.\n\nHal says it means they haven't decided which number."]),
    ("better", "Orientation, Slide 14", "unsigned", [
        "WE MAKE WORLDS BETTER!\n\nUnderneath, in pen: \"Better for who?\"\n\nUnderneath that, in a different pen: \"Whom.\"",
        "Underneath that, in very neat handwriting:\n\n\"Better.\""]),
]

LANG = "src/main/resources/assets/middlemanagement/lang/en_us.json"
JAVA = "src/main/java/com/middlemanagement/worldgen/EmployeeNotes.java"

def main():
    for nid, title, author, pages in NOTES:
        assert len(title) <= 32, title
        for p in pages:
            assert len(p) <= 260, (nid, len(p))
    d = json.load(open(LANG), object_pairs_hook=collections.OrderedDict)
    for k in [k for k in d if k.startswith("middlemanagement.note.")]:
        del d[k]
    for nid, title, author, pages in NOTES:
        for i, p in enumerate(pages):
            d[f"middlemanagement.note.{nid}.{i}"] = p
    json.dump(d, open(LANG, "w"), indent=2, ensure_ascii=False)
    open(LANG, "a").write("\n")
    lines = []
    for nid, title, author, pages in NOTES:
        lines.append(f'            new Note("{nid}", "{title}", "{author}", {len(pages)})')
    src = open(JAVA).read()
    src = re.sub(r"(// GENERATED START\n).*?([ \t]*// GENERATED END)", lambda m: m.group(1) + ",\n".join(lines) + "\n" + m.group(2).lstrip("\n"), src, flags=re.S)
    open(JAVA, "w").write(src)
    print(f"{len(NOTES)} notes")

if __name__ == "__main__":
    main()
