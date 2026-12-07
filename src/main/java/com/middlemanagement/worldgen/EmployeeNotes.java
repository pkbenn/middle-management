package com.middlemanagement.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Notes former employees left behind: written books on lecterns around the tower, some silly, some kind, a few that
 * don't sit quite right. One lectern in the cafeteria, one in every upper floor's reading lounge, and one in the
 * meeting room on even floors. Each tower shuffles the notes its own way, so no note repeats within a tower.
 *
 * The page text lives in the lang file (middlemanagement.note.&lt;id&gt;.&lt;page&gt;); tools/notes.py writes both it and
 * the list below.
 */
public final class EmployeeNotes {
    /** A note: lang id, book title (at most 32 characters), who signed it, and how many pages. */
    public record Note(String id, String title, String author, int pages) {}

    /** A lectern spot on a floor, relative to the tower origin's floor base (dy 1 = standing on the floor). */
    public record Spot(int x, int z, Direction facing) {}

    public static final List<Note> NOTES = List.of(
            // GENERATED START
            new Note("desk_14", "To Whoever Gets Desk 14", "Marjorie, Accounts", 2),
            new Note("lunch", "LUNCH POLICY", "R.", 2),
            new Note("day_one", "Day 1", "Theo, Logistics", 2),
            new Note("fern", "Re: The Fern", "Priya, Facilities", 2),
            new Note("meeting", "Meeting Notes", "Gus, Sales", 1),
            new Note("retirement", "Retirement Speech (Draft)", "Walt, Security", 2),
            new Note("vending", "Form 27-C", "Linda, HR", 2),
            new Note("dear_mia", "Dear Mia", "Dad", 2),
            new Note("learned", "Things I've Learned", "Ola, Biodiversity", 2),
            new Note("ships", "Ship 7", "Ken, Dock Crew", 2),
            new Note("santa", "Secret Santa", "Bev, Accounts", 2),
            new Note("review", "Performance Review", "Dale", 2),
            new Note("coffee", "Coffee", "Ines, IT", 1),
            new Note("founder", "Notes on the Founder", "unsigned", 2),
            new Note("gratitude", "Gratitude Journal", "Pat, Reception", 2),
            new Note("lost_found", "Lost and Found", "Facilities", 2),
            new Note("new_hire", "For the New Hire", "Rosa, Senior Manager", 2),
            new Note("fire_drill", "Fire Drill Results", "Safety Officer", 2),
            new Note("haiku", "Haiku", "Jun, Copy Room", 2),
            new Note("maps", "The Map Room", "Ade, Cartography", 2),
            new Note("birthday", "Birthday Card", "Everyone", 2),
            new Note("stairwell", "Stairwell", "Nadia, Floor Warden", 2),
            new Note("ooo", "Out of Office", "Marcus", 2),
            new Note("interview", "What the Interview Asked", "Clara, Operations", 2),
            new Note("sticky", "Sticky Note", "Benny", 1),
            new Note("thank_you", "Thank You", "Hollis, Night Shift", 2),
            new Note("suggestions", "Suggestion Box", "Anonymous", 2),
            new Note("pike", "Lab Notes, Page 41", "Dr. Pike", 2),
            new Note("stars", "Night Shift Observation", "unsigned", 2),
            new Note("treeline", "The Treeline", "unsigned", 2),
            new Note("brian_visit", "Visit from the Home Office", "Deb, Accounts", 2),
            new Note("steven", "Re: Stairwell Graffiti", "Facilities", 2),
            new Note("nineteen", "The Toast", "Theo, Logistics", 2),
            new Note("warmly", "Archive Request", "Ruth, Records", 2),
            new Note("torches", "FACILITIES NOTICE", "Facilities", 2),
            new Note("policy_93", "Policy 9.3", "Human Resources", 2),
            new Note("census", "Census Form, Village 6", "Ola, Biodiversity", 2),
            new Note("numbers", "Overheard in the Mailroom", "Kip, Mailroom", 2),
            new Note("better", "Orientation, Slide 14", "unsigned", 2)
            // GENERATED END
    );

    private static final Spot CAFETERIA = new Spot(8, 28, Direction.NORTH);
    private static final Spot LOUNGE = new Spot(1, 20, Direction.EAST);
    private static final Spot MEETING = new Spot(39, 2, Direction.WEST);

    private EmployeeNotes() {}

    /** The lectern spots on a floor, in a fixed order. */
    public static List<Spot> spots(int floor) {
        if (floor <= 1) return List.of(CAFETERIA);
        return floor % 2 == 0 ? List.of(LOUNGE, MEETING) : List.of(LOUNGE);
    }

    /** The lectern block for (x, z) on {@code floor} at dy 1, or null if there's no lectern there. */
    public static BlockState lecternAt(int floor, int x, int z) {
        for (Spot s : spots(floor)) {
            if (s.x == x && s.z == z) {
                return Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, s.facing).setValue(LecternBlock.HAS_BOOK, true);
            }
        }
        return null;
    }

    /** Which note sits at spot {@code index} of {@code floor} in the tower at {@code origin}. */
    public static Note noteFor(BlockPos origin, int floor, int index) {
        int k = index;
        for (int f = 1; f < floor; f++) k += spots(f).size();
        List<Note> order = new ArrayList<>(NOTES);
        Collections.shuffle(order, new Random(origin.asLong() ^ 0x5EEDF11EL));
        return order.get(k % order.size());
    }

    /** The note as a written book. Its pages are translated on the reader's side. */
    public static ItemStack book(Note note) {
        List<Filterable<Component>> pages = new ArrayList<>();
        for (int i = 0; i < note.pages; i++) {
            pages.add(Filterable.passThrough(Component.translatable("middlemanagement.note." + note.id + "." + i)));
        }
        ItemStack stack = new ItemStack(Items.WRITTEN_BOOK);
        stack.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(note.title), note.author, 0, pages, true));
        return stack;
    }

    /**
     * Puts the notes on the lecterns of {@code floor}, for the lecterns inside {@code box} (null = all of them). Lecterns
     * that already hold a book are left alone.
     */
    public static void fill(LevelAccessor level, BlockPos origin, int floor, BoundingBox box) {
        List<Spot> spots = spots(floor);
        int base = origin.getY() + TowerLayout.floorBaseY(floor) + 1;
        for (int i = 0; i < spots.size(); i++) {
            Spot s = spots.get(i);
            BlockPos pos = new BlockPos(origin.getX() + s.x, base, origin.getZ() + s.z);
            if (box != null && !box.isInside(pos)) continue;
            if (level.getBlockEntity(pos) instanceof LecternBlockEntity lectern && !lectern.hasBook()) {
                lectern.setBook(book(noteFor(origin, floor, i)));
            }
        }
    }
}
