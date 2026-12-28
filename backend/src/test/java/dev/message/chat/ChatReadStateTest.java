package dev.message.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.message.user.AppUser;
import org.junit.jupiter.api.Test;

class ChatReadStateTest {

    @Test
    void readCursorOnlyMovesForward() {
        AppUser first = new AppUser("first", "password");
        AppUser second = new AppUser("second", "password");
        Chat chat = new Chat(first, second);
        ChatReadState state = new ChatReadState(chat, first, 12L);

        state.markReadThrough(9L);
        assertEquals(12L, state.getLastReadMessageId());

        state.markReadThrough(18L);
        assertEquals(18L, state.getLastReadMessageId());
    }

    @Test
    void readCursorCanBeInitializedFromFirstReadMessage() {
        AppUser first = new AppUser("first", "password");
        AppUser second = new AppUser("second", "password");
        Chat chat = new Chat(first, second);
        ChatReadState state = new ChatReadState(chat, first, null);

        state.markReadThrough(3L);

        assertEquals(3L, state.getLastReadMessageId());
    }
}
