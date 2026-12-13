package com.termux.app.settings;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

/** The language picker's hold-to-two-choices mapping, pure so it tests without a window. */
public class AppLanguageTest {

    @Test
    public void russianTagsPickRussianEverythingElseEnglish() {
        assertEquals(AppLanguage.CHOICE_RUSSIAN, AppLanguage.choiceForLanguageTag("ru"));
        assertEquals(AppLanguage.CHOICE_RUSSIAN, AppLanguage.choiceForLanguageTag("ru-RU"));
        assertEquals(AppLanguage.CHOICE_RUSSIAN, AppLanguage.choiceForLanguageTag("ru_RU"));
        assertEquals(AppLanguage.CHOICE_ENGLISH, AppLanguage.choiceForLanguageTag("en"));
        assertEquals(AppLanguage.CHOICE_ENGLISH, AppLanguage.choiceForLanguageTag("en-US"));
        assertEquals(AppLanguage.CHOICE_ENGLISH, AppLanguage.choiceForLanguageTag("de"));
        assertEquals(AppLanguage.CHOICE_ENGLISH, AppLanguage.choiceForLanguageTag(""));
        assertEquals(AppLanguage.CHOICE_ENGLISH, AppLanguage.choiceForLanguageTag(null));
    }

    @Test
    public void storedChoicesNormalizeToTheTwoOffered() {
        assertEquals(AppLanguage.CHOICE_RUSSIAN, AppLanguage.normalizeChoice("ru"));
        assertEquals(AppLanguage.CHOICE_ENGLISH, AppLanguage.normalizeChoice("en"));
        assertEquals(AppLanguage.CHOICE_ENGLISH, AppLanguage.normalizeChoice("fr"));
        assertEquals(AppLanguage.CHOICE_ENGLISH, AppLanguage.normalizeChoice(null));
    }
}
