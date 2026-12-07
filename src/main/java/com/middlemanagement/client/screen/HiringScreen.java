package com.middlemanagement.client.screen;

import com.middlemanagement.career.TerminalActions;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

/**
 * The lobby interview. Text types itself out, the terminal asks a few almost-normal questions, then offers a job.
 * Every answer is accepted. The company already knows.
 */
public class HiringScreen extends TerminalScreen {
    private static final int QUESTION_COUNT = 13;
    private static final int RESPONSE_COUNT = 8;

    private enum Stage { INTRO, QUESTION, RESPONSE, OFFER, DECLINED }

    private final List<Integer> questions = new ArrayList<>();
    private final RandomSource random = RandomSource.create();
    private Stage stage = Stage.INTRO;
    private int questionIndex;
    private String fullText = "";
    private int shown;

    public HiringScreen(BlockPos source) {
        super(Component.translatable("middlemanagement.hiring.title"), source);
        List<Integer> pool = new ArrayList<>();
        for (int i = 0; i < QUESTION_COUNT; i++) pool.add(i);
        int count = 3 + random.nextInt(3); // 3 to 5 questions
        for (int i = 0; i < count; i++) questions.add(pool.remove(random.nextInt(pool.size())));
        setText(Component.translatable("middlemanagement.hiring.intro").getString());
    }

    private void setText(String text) {
        fullText = text;
        shown = 0;
        if (minecraft != null) {
            rebuildWidgets();
        }
    }

    private boolean typingDone() {
        return shown >= fullText.length();
    }

    @Override
    public void tick() {
        super.tick();
        if (!typingDone()) {
            shown = Math.min(fullText.length(), shown + 2);
            if (ticks % 3 == 0) click(1.8F + random.nextFloat() * 0.4F);
            if (typingDone()) rebuildWidgets();
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!typingDone()) {
            shown = fullText.length();
            rebuildWidgets();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void init() {
        super.init();
        if (!typingDone()) return;
        int y = top + PANEL_H - 22;
        int x = left + 14;
        switch (stage) {
            case INTRO -> addRenderableWidget(new TerminalButton(x, y, Component.translatable("middlemanagement.hiring.begin"), this::nextQuestion));
            case QUESTION -> {
                TerminalButton yes = new TerminalButton(x, y, Component.translatable("middlemanagement.hiring.yes"), this::answer);
                addRenderableWidget(yes);
                addRenderableWidget(new TerminalButton(x + yes.getWidth() + 12, y, Component.translatable("middlemanagement.hiring.no"), this::answer));
            }
            case RESPONSE -> addRenderableWidget(new TerminalButton(x, y, Component.translatable("middlemanagement.hiring.continue"), this::nextQuestion));
            case OFFER -> {
                TerminalButton accept = new TerminalButton(x, y, Component.translatable("middlemanagement.hiring.accept"), () -> {
                    send(TerminalActions.HIRE, "", 0);
                    onClose();
                });
                addRenderableWidget(accept);
                addRenderableWidget(new TerminalButton(x + accept.getWidth() + 12, y, Component.translatable("middlemanagement.hiring.decline"), () -> {
                    stage = Stage.DECLINED;
                    setText(Component.translatable("middlemanagement.hiring.declined").getString());
                }));
            }
            case DECLINED -> addRenderableWidget(new TerminalButton(x, y, Component.translatable("middlemanagement.hiring.leave"), this::onClose));
        }
    }

    private void nextQuestion() {
        if (questionIndex >= questions.size()) {
            stage = Stage.OFFER;
            setText(Component.translatable("middlemanagement.hiring.offer").getString());
            return;
        }
        stage = Stage.QUESTION;
        setText(Component.translatable("middlemanagement.hiring.q" + questions.get(questionIndex)).getString());
        questionIndex++;
    }

    private void answer() {
        stage = Stage.RESPONSE;
        setText(Component.translatable("middlemanagement.hiring.r" + random.nextInt(RESPONSE_COUNT)).getString());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        text(g, Component.translatable("middlemanagement.hiring.header"), left + 14, top + 10, DIM);
        g.fill(left + 14, top + 22, left + PANEL_W - 14, top + 23, DIM);
        String visible = fullText.substring(0, shown) + (cursorOn() ? "_" : " ");
        wrapped(g, Component.literal(visible), left + 14, top + 34, PANEL_W - 28, GREEN);
    }
}
