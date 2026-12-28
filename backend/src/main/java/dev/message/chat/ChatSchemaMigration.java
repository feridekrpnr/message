package dev.message.chat;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class ChatSchemaMigration implements ApplicationRunner {

    private final JdbcTemplate jdbc;

    public ChatSchemaMigration(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        jdbc.execute("""
                ALTER TABLE chat_messages
                ALTER COLUMN media_content_type TYPE varchar(150)
                """);
        jdbc.execute("""
                INSERT INTO chat_read_states (chat_id, user_id, last_read_message_id)
                SELECT existing_chats.id, participants.user_id, latest_message.id
                FROM chats existing_chats
                JOIN (
                    SELECT id AS chat_id, user_one_id AS user_id FROM chats
                    UNION
                    SELECT id AS chat_id, user_two_id AS user_id FROM chats
                    UNION
                    SELECT chat_id, user_id FROM chat_participants
                ) participants ON participants.chat_id = existing_chats.id
                LEFT JOIN LATERAL (
                    SELECT id FROM chat_messages
                    WHERE chat_id = existing_chats.id
                    ORDER BY id DESC LIMIT 1
                ) latest_message ON true
                ON CONFLICT (chat_id, user_id) DO NOTHING
                """);
        jdbc.execute("""
                DO $$
                DECLARE constraint_row RECORD;
                BEGIN
                    FOR constraint_row IN
                        SELECT constraint_info.conname
                        FROM pg_constraint constraint_info
                        WHERE constraint_info.conrelid = 'chats'::regclass
                          AND constraint_info.contype = 'u'
                          AND (
                              SELECT array_agg(attribute.attname::text ORDER BY attribute.attname::text)
                              FROM unnest(constraint_info.conkey) AS key_column(attnum)
                              JOIN pg_attribute attribute
                                ON attribute.attrelid = constraint_info.conrelid
                               AND attribute.attnum = key_column.attnum
                          ) = ARRAY['user_one_id', 'user_two_id']::text[]
                    LOOP
                        EXECUTE format('ALTER TABLE chats DROP CONSTRAINT %I', constraint_row.conname);
                    END LOOP;
                END
                $$;
                """);
        jdbc.execute("""
                CREATE UNIQUE INDEX IF NOT EXISTS chats_direct_pair_unique
                ON chats (user_one_id, user_two_id)
                WHERE group_chat = false
                """);
    }
}
