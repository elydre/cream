package io.github.elydre.cream.client;

import io.github.elydre.cream.networking.ComputerClosePayload;
import io.github.elydre.cream.networking.ComputerKeyPayload;

import java.util.ArrayList;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

import com.mojang.blaze3d.platform.InputConstants;

public class ComputerScreen extends Screen {
    private static final int FONT_X = 6;
    private static final int FONT_Y = 10;
    private static final int SCREEN_BORDER = 5;
    private static boolean ctrlPressed = false;
    private static final int[] COLORS = {
        0xFF000000,
        0xFFAA0000,
        0xFF00AA00,
        0xFFAAAA00,
        0xFF0000AA,
        0xFFAA00AA,
        0xFF00AAAA,
        0xFFAAAAAA,
        0xFF555555,
        0xFFFF5555,
        0xFF55FF55,
        0xFFFFFF55,
        0xFF5555FF,
        0xFFFF55FF,
        0xFF55FFFF,
        0xFFFFFFFF
    };


    private final BlockPos computerPos;
    private short[] cachedScreen;
    private BackgroundRun[] backgroundRuns = new BackgroundRun[0];
    private TextRun[] textRuns = new TextRun[0];
    private static final FontDescription TERMINAL_FONT =
        new FontDescription.Resource(
                Identifier.fromNamespaceAndPath("cream", "terminal")
        );

    public ComputerScreen(BlockPos computerPos) {
        super(Component.literal("computer"));
        this.computerPos = computerPos;
    }

    @Override
    protected void init() {
        super.init();
        minecraft.textInputManager().startTextInput(this);
    }

    private static int color4bit_to_mc(int color) {
        if (color > 15)
            return 0xFFFFFFFF;

        return COLORS[color];
    }

    private void updateRenderRuns(short[] screen) {
        if (screen == cachedScreen) {
            return;
        }

        ArrayList<BackgroundRun> backgrounds = new ArrayList<>();
        ArrayList<TextRun> texts = new ArrayList<>();

        for (int y = 0; y < 25; y++) {
            int rowStart = y * 80;

            for (int x = 0; x < 80;) {
                int backgroundColor = (screen[rowStart + x] >> 12) & 0x0F;
                int runEnd = x + 1;
                while (backgroundColor != 0 && runEnd < 80
                        && ((screen[rowStart + runEnd] >> 12) & 0x0F) == backgroundColor) {
                    runEnd++;
                }

                if (backgroundColor != 0) {
                    backgrounds.add(new BackgroundRun(x, y, runEnd - x, color4bit_to_mc(backgroundColor)));
                }

                x = runEnd;
            }

            for (int x = 0; x < 80;) {
                char firstCharacter = (char) (screen[rowStart + x] & 0xFF);
                if (firstCharacter == 0 || firstCharacter == ' ') {
                    x++;
                    continue;
                }

                int foregroundColor = (screen[rowStart + x] >> 8) & 0x0F;
                int runEnd = x + 1;
                while (!Character.isISOControl(firstCharacter)
                        && runEnd < 80
                        && isRenderableCharacter(screen[rowStart + runEnd])
                        && ((screen[rowStart + runEnd] >> 8) & 0x0F) == foregroundColor) {
                    runEnd++;
                }

                StringBuilder line = new StringBuilder(runEnd - x);
                for (int characterX = x; characterX < runEnd; characterX++) {
                    char character = (char) (screen[rowStart + characterX] & 0xFF);
                    line.append(character);
                }

                Component text = Component.literal(line.toString())
                        .setStyle(Style.EMPTY.withFont(TERMINAL_FONT));
                texts.add(new TextRun(x, y, text, color4bit_to_mc(foregroundColor)));
                x = runEnd;
            }
        }

        cachedScreen = screen;
        backgroundRuns = backgrounds.toArray(BackgroundRun[]::new);
        textRuns = texts.toArray(TextRun[]::new);
    }

    private static boolean isRenderableCharacter(short cell) {
        char character = (char) (cell & 0xFF);
        return character != 0 && character != ' ' && !Character.isISOControl(character);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        short[] screen = ComputerClientState.getScreen(computerPos);

        // calculate the starting position to center the screen
        int startX = (this.width - 80 * FONT_X) / 2;
        int startY = (this.height - 25 * (FONT_Y+1)) / 2;

        // draw a black rectangle
        graphics.fill(
                startX - SCREEN_BORDER,
                startY - SCREEN_BORDER,
                startX + 80 * FONT_X + SCREEN_BORDER,
                startY + 25 * (FONT_Y+1) + SCREEN_BORDER,
                0xFF000000
        );

        if (screen == null) {
            return;
        }

        updateRenderRuns(screen);

        for (BackgroundRun run : backgroundRuns) {
            graphics.fill(
                    startX + run.x() * FONT_X,
                    startY + run.y() * (FONT_Y + 1),
                    startX + (run.x() + run.length()) * FONT_X,
                    startY + (run.y() + 1) * (FONT_Y + 1),
                    run.color()
            );
        }

        for (TextRun run : textRuns) {
            graphics.text(
                    font,
                    run.text(),
                    startX + run.x() * FONT_X,
                    startY + run.y() * (FONT_Y + 1),
                    run.color(),
                    false
            );
        }

        int cursorPosition = ComputerClientState.getCursorPosition(computerPos);
        int cursorX = startX + (cursorPosition % 80) * FONT_X;
        int cursorY = startY + (cursorPosition / 80) * (FONT_Y + 1);
        graphics.fill(cursorX, cursorY - 1, cursorX + 1, cursorY + FONT_Y - 1, 0xFFFF0000);
    }

    private record BackgroundRun(int x, int y, int length, int color) {}

    private record TextRun(int x, int y, Component text, int color) {}

    @Override
    public boolean keyPressed(KeyEvent event) {
        // static variable to save ctrl key state

        if (event.key() == InputConstants.KEY_ESCAPE) {
            onClose();
            return true;
        }

        if (event.key() == InputConstants.KEY_LCONTROL || event.key() == InputConstants.KEY_RCONTROL) {
            ctrlPressed = true;
            return true;
        }

        char key = switch (event.key()) {
            case InputConstants.KEY_BACKSPACE -> '\b';
            case InputConstants.KEY_DELETE -> 0x7F;
            case InputConstants.KEY_RETURN -> '\r';
            case InputConstants.KEY_TAB -> '\t';
            case InputConstants.KEY_UP -> 'R';
            case InputConstants.KEY_DOWN -> 'Q';
            case InputConstants.KEY_LEFT -> 'P';
            case InputConstants.KEY_RIGHT -> 'O';
            default -> 0;
        };

        if (key == 0) {
            return false;
        }

        for (int i = 3; i <= 4; i++) {
            ClientPlayNetworking.send(
                    new ComputerKeyPayload(
                            computerPos,
                            (i << 16) | (key & 0x7FFF) | (ctrlPressed ? 0x8000 : 0)
                    )
            );
        }

        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        int key = event.codepoint();

        if (key == 0) {
            return false;
        }

        for (int i = 1; i <= 2; i++) {
            ClientPlayNetworking.send(
                    new ComputerKeyPayload(
                            computerPos,
                            (i << 16) | (key & 0xFFFF)
                    )
            );
        }

        return true;
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (event.key() == InputConstants.KEY_LCONTROL || event.key() == InputConstants.KEY_RCONTROL) {
            ctrlPressed = false;
        }

        return true;
    }

    @Override
    public void onClose() {
        minecraft.textInputManager().stopTextInput(this);
        minecraft.gui.setScreen(null);

        ClientPlayNetworking.send(new ComputerClosePayload(computerPos));

        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
