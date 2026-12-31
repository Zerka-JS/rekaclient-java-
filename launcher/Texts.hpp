#pragma once

/// Everything that the launcher says, in the language of Windows (French, or English for all the others).
struct Texts {
    const wchar_t* play;
    const wchar_t* working;
    const wchar_t* activated;

    const wchar_t* maintenance;     ///< After the number of a version that does not work for now
    const wchar_t* soon;            ///< After the number of a version that is not in this program yet
    const wchar_t* closed;
    const wchar_t* open;
    const wchar_t* installing;
    const wchar_t* chooseBefore;    ///< The number of the version of Minecraft goes between these two
    const wchar_t* chooseAfter;
    const wchar_t* closeLauncher;
    const wchar_t* neverOpened;
    const wchar_t* inside;
    const wchar_t* cannotStart;
    const wchar_t* failed;
    const wchar_t* stillRuns;       ///< A Minecraft without a window keeps our files open

    const wchar_t* cancel;
    const wchar_t* signingIn;
    const wchar_t* inBrowser;
    const wchar_t* downloadingGame; ///< Followed by a percentage
    const wchar_t* starting;
    const wchar_t* gameStopped;
    const wchar_t* launcherAsks;
    const wchar_t* offline;
    const wchar_t* noGame;
    const wchar_t* noXbox;
    const wchar_t* child;
    const wchar_t* signInFailed;
    const wchar_t* browserDone;     ///< In the browser, like the next one
    const wchar_t* browserRefused;
    const wchar_t* accountTitle;
    const wchar_t* accountNone;
    const wchar_t* accountKnown;    ///< Followed by the name of the player

    const wchar_t* lightTitle;
    const wchar_t* lightOff;
    const wchar_t* lightOn;
    const wchar_t* lightGameOpen;
    const wchar_t* lightNeverStarted;
    const wchar_t* lightFailed;

    const wchar_t* megaTitle;
    const wchar_t* megaDetails;
    const wchar_t* distanceTitle;
    const wchar_t* distanceOfGame;
    const wchar_t* chunks;          ///< After a number
    const wchar_t* particlesTitle;
    const wchar_t* particlesDetails;
    const wchar_t* cardTitle;
    const wchar_t* cardDetails;
    const wchar_t* measure;

    const wchar_t* home;
    const wchar_t* cosmetics;
    const wchar_t* outfits;
    const wchar_t* performance;
    const wchar_t* settings;

    const wchar_t* nothing;         ///< Shown for a kind of cosmetics that the player does not use
    const wchar_t* swordColor;      ///< The knife skin that nobody chose
    const wchar_t* random;
    const wchar_t* removeAll;
    const wchar_t* dragToTurn;
    const wchar_t* sentToGame;
    const wchar_t* cosmeticsFailed;

    const wchar_t* search;          ///< In the empty box
    const wchar_t* nothingFound;
    const wchar_t* readyOutfits;
    const wchar_t* outfit;          ///< Followed by its number
    const wchar_t* keepOutfit;
    const wchar_t* copyCode;
    const wchar_t* pasteCode;
    const wchar_t* forgetOutfit;
    const wchar_t* outfitHelp;
    const wchar_t* outfitKept;
    const wchar_t* outfitWorn;
    const wchar_t* outfitEmpty;
    const wchar_t* outfitForgotten;
    const wchar_t* outfitNotChosen;
    const wchar_t* codeCopied;
    const wchar_t* codeWorn;
    const wchar_t* codeWrong;
    const wchar_t* outfitFailed;

    const wchar_t* everyoneTitle;
    const wchar_t* everyoneDetails;
    const wchar_t* inspectTitle;
    const wchar_t* inspectDetails;
    const wchar_t* inspectSneak;    ///< On the key, when there is none
    const wchar_t* inspectWait;
    const wchar_t* inspectHelp;
    const wchar_t* holdTitle;
    const wchar_t* holdDetails;
    const wchar_t* handFov;
    const wchar_t* knifeSize;
    const wchar_t* titleScreenTitle;
    const wchar_t* titleScreenDetails;

    const wchar_t* update;          ///< Followed by the number of the version
    const wchar_t* downloading;     ///< Followed by a percentage
    const wchar_t* updateFailed;
    const wchar_t* cannotReplace;
    const wchar_t* updatesTitle;
    const wchar_t* updatesDetails;
    const wchar_t* upToDate;        ///< On the side, under the number of the version
    const wchar_t* searchTitle;
    const wchar_t* searchInstalled; ///< Followed by the number of this version, like the next one
    const wchar_t* searchNothing;
    const wchar_t* searchFound;     ///< Followed by the number of the new version
    const wchar_t* searching;
    const wchar_t* searchFailed;

    const wchar_t* themeTitle;
    const wchar_t* themes[6];       ///< See Drawing::useTheme()
    const wchar_t* chooseCape;      ///< The title of the window that asks for the picture
    const wchar_t* capeFailed;
    const wchar_t* capeAgain;

    const wchar_t* folder;
    const wchar_t* folderDetails;
    const wchar_t* source;
    const wchar_t* sourceDetails;
    const wchar_t* notice;

    bool isFrench;

    static const Texts& get();
};
