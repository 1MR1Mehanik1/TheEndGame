package the_end_game.init.item.etericon.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import the_end_game.init.item.etericon.EtericonApi;
import the_end_game.init.item.etericon.book.BookCatalog;
import the_end_game.init.item.etericon.book.BookEntry;
import the_end_game.init.item.etericon.book.BookManager;
import the_end_game.init.item.etericon.book.EntryState;
import the_end_game.init.item.etericon.book.data.EtericonValidator;
import the_end_game.init.item.theory.research.TheoryResearchRegistry;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public final class EtericonCommands {
    public static LiteralArgumentBuilder<CommandSourceStack> study() {
        return Commands.literal("study")
                .then(Commands.literal("get")
                        .then(entryNode(true))
                        .then(categoryNode(true))
                        .then(allNode(true)))
                .then(Commands.literal("forget")
                        .then(entryNode(false))
                        .then(categoryNode(false))
                        .then(allNode(false)))
                .then(Commands.literal("theory")
                        .then(Commands.argument("theory", ResourceLocationArgument.id())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(TheoryResearchRegistry.ids(), builder))
                                .executes(context -> applyTheory(context, context.getSource().getPlayerOrException(), ResourceLocationArgument.getId(context, "theory")))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(context -> applyTheory(context, EntityArgument.getPlayer(context, "player"), ResourceLocationArgument.getId(context, "theory"))))));
    }

    public static LiteralArgumentBuilder<CommandSourceStack> validation() {
        return Commands.literal("validate").executes(EtericonCommands::validate);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> entryNode(boolean grant) {
        return Commands.literal("entry")
                .then(Commands.argument("entry", ResourceLocationArgument.id())
                        .suggests(EtericonCommands::suggestEntries)
                        .executes(context -> applyEntry(context, context.getSource().getPlayerOrException(), grant))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> applyEntry(context, EntityArgument.getPlayer(context, "player"), grant))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> categoryNode(boolean grant) {
        return Commands.literal("category")
                .then(Commands.argument("category", ResourceLocationArgument.id())
                        .suggests(EtericonCommands::suggestCategories)
                        .executes(context -> applyCategory(context, context.getSource().getPlayerOrException(), grant))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> applyCategory(context, EntityArgument.getPlayer(context, "player"), grant))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> allNode(boolean grant) {
        return Commands.literal("all")
                .executes(context -> applyAll(context, context.getSource().getPlayerOrException(), grant))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(context -> applyAll(context, EntityArgument.getPlayer(context, "player"), grant)));
    }

    private static int applyEntry(CommandContext<CommandSourceStack> context, ServerPlayer target, boolean grant) {
        ResourceLocation id = ResourceLocationArgument.getId(context, "entry");
        BookCatalog catalog = BookManager.getOrJavaOnly();
        if (catalog.entry(id) == null) {
            context.getSource().sendFailure(Component.translatable("commands.the_end_game.etericon.unknown_entry", id.toString()));
            return 0;
        }
        if (grant) { grantEntries(target, catalog, List.of(id)); }
        else { EtericonApi.setState(target, id, EntryState.LOCKED); }
        String key = grant ? "commands.the_end_game.etericon.get.entry" : "commands.the_end_game.etericon.forget.entry";
        context.getSource().sendSuccess(() -> Component.translatable(key, id.toString(), target.getDisplayName()), true);
        return 1;
    }

    private static int applyCategory(CommandContext<CommandSourceStack> context, ServerPlayer target, boolean grant) {
        ResourceLocation category = ResourceLocationArgument.getId(context, "category");
        BookCatalog catalog = BookManager.getOrJavaOnly();
        if (catalog.chapter(category) == null) {
            context.getSource().sendFailure(Component.translatable("commands.the_end_game.etericon.unknown_category", category.toString()));
            return 0;
        }
        List<BookEntry> entries = catalog.entriesFor(category);
        if (entries.isEmpty()) {
            context.getSource().sendFailure(Component.translatable("commands.the_end_game.etericon.empty_category", category.toString()));
            return 0;
        }
        List<ResourceLocation> ids = new ArrayList<>();
        for (BookEntry entry : entries) { ids.add(entry.id()); }
        if (grant) { grantEntries(target, catalog, ids); }
        else { EtericonApi.setStates(target, ids, EntryState.LOCKED); }
        String key = grant ? "commands.the_end_game.etericon.get.category" : "commands.the_end_game.etericon.forget.category";
        context.getSource().sendSuccess(() -> Component.translatable(key, category.toString(), target.getDisplayName()), true);
        return ids.size();
    }

    private static int applyAll(CommandContext<CommandSourceStack> context, ServerPlayer target, boolean grant) {
        BookCatalog catalog = BookManager.getOrJavaOnly();
        if (grant && catalog.entries().isEmpty()) {
            context.getSource().sendFailure(Component.translatable("commands.the_end_game.etericon.empty"));
            return 0;
        }
        if (grant) {
            grantEntries(target, catalog, catalog.entries().keySet());
        } else {
            EtericonApi.getProgress(target).resetEntries(catalog);
            EtericonApi.sync(target);
        }
        String key = grant ? "commands.the_end_game.etericon.get.all" : "commands.the_end_game.etericon.forget.all";
        context.getSource().sendSuccess(() -> Component.translatable(key, target.getDisplayName()), true);
        return catalog.entries().size();
    }

    private static void grantEntries(ServerPlayer target, BookCatalog catalog, Collection<ResourceLocation> ids) {
        EtericonApi.getProgress(target).grantEntries(catalog, ids);
        EtericonApi.sync(target);
    }

    private static int applyTheory(CommandContext<CommandSourceStack> context, ServerPlayer target, ResourceLocation theory) {
        EtericonApi.completeTheory(target, theory);
        context.getSource().sendSuccess(() -> Component.translatable("commands.the_end_game.etericon.theory", theory.toString(), target.getDisplayName()), true);
        return 1;
    }

    private static int validate(CommandContext<CommandSourceStack> context) {
        List<EtericonValidator.Issue> issues = EtericonValidator.validate(BookManager.getOrJavaOnly());
        long errors = EtericonValidator.errorCount(issues);
        long warnings = EtericonValidator.warningCount(issues);
        if (issues.isEmpty()) {
            context.getSource().sendSuccess(() -> Component.translatable("commands.the_end_game.etericon.validate.ok"), false);
            return 1;
        }
        context.getSource().sendSuccess(() -> Component.translatable("commands.the_end_game.etericon.validate.summary", errors, warnings), false);
        int shown = 0;
        for (EtericonValidator.Issue issue : issues) {
            if (shown >= 10) { break; }
            context.getSource().sendSuccess(() -> Component.literal(issue.toString()), false);
            shown++;
        }
        return errors == 0 ? 1 : 0;
    }

    private static CompletableFuture<Suggestions> suggestEntries(CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) {
        for (ResourceLocation id : BookManager.getOrJavaOnly().entries().keySet()) { builder.suggest(id.toString()); }
        return builder.buildFuture();
    }

    private static CompletableFuture<Suggestions> suggestCategories(CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) {
        for (ResourceLocation id : BookManager.getOrJavaOnly().chapters().keySet()) { builder.suggest(id.toString()); }
        return builder.buildFuture();
    }
}
