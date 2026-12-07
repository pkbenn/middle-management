package com.middlemanagement.compat.guideme;

import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.HandbookUnlocks;
import com.middlemanagement.client.ClientCareer;
import guideme.compiler.IndexingContext;
import guideme.compiler.IndexingSink;
import guideme.compiler.PageCompiler;
import guideme.compiler.tags.BlockTagCompiler;
import guideme.compiler.tags.MdxAttrs;
import guideme.document.block.LytBlockContainer;
import guideme.document.block.LytParagraph;
import guideme.libs.mdast.mdx.model.MdxJsxElementFields;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.Set;

/**
 * {@code <Unlock when="level:4">...</Unlock>}: the content inside shows only once the reader meets the condition (see
 * career/HandbookUnlocks); until then a short note says how to open it. GuideME compiles a page each time it's opened,
 * so an entry opens the next time you look. Attributes:
 * <ul>
 *   <li>{@code quiet}: show nothing at all while locked (for links to secret pages);</li>
 *   <li>{@code secret}: keep the content out of the handbook's search, so searching can't spoil it.</li>
 * </ul>
 * Creative players see everything.
 */
public class UnlockCompiler extends BlockTagCompiler {
    @Override
    public Set<String> getTagNames() {
        return Set.of("Unlock");
    }

    @Override
    protected void compile(PageCompiler compiler, LytBlockContainer parent, MdxJsxElementFields el) {
        String when = MdxAttrs.getString(compiler, parent, el, "when", "");
        CareerData data = ClientCareer.get();
        var player = Minecraft.getInstance().player;
        if ((player != null && player.isCreative()) || HandbookUnlocks.test(data, when)) {
            compiler.compileBlockContext(el.children(), parent);
            return;
        }
        if (el.hasAttribute("quiet")) return;
        LytParagraph note = new LytParagraph();
        note.appendComponent(Component.translatable("middlemanagement.handbook.locked").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.BOLD));
        note.appendBreak();
        note.appendComponent(HandbookUnlocks.hint(data, when).copy().withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        parent.append(note);
    }

    @Override
    public void index(IndexingContext indexer, MdxJsxElementFields el, IndexingSink sink) {
        if (!el.hasAttribute("secret")) super.index(indexer, el, sink);
    }
}
