package pers.roinflam.kuvalich.mc112.command;

import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import pers.roinflam.kuvalich.mc112.command.brigadier.Message;

/** Brigadier 报错文字的载体：带着 1.12.2 的文字组件，发给玩家时按玩家的语言翻译。 */
public final class ComponentMessage implements Message {

    private final ITextComponent component;

    public ComponentMessage(ITextComponent component) {
        this.component = component;
    }

    public ITextComponent getComponent() {
        return component.createCopy();
    }

    @Override
    public String getString() {
        return component.getUnformattedText();
    }

    public static ITextComponent toText(Message message) {
        if (message instanceof ComponentMessage m) {
            return m.getComponent();
        }
        return new TextComponentString(message == null ? "" : message.getString());
    }
}
