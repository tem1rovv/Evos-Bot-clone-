package org.example.botservice;

import lombok.SneakyThrows;
import org.example.Util;
import org.example.entity.Basket;
import org.example.entity.UserPhoneNumber;
import org.example.entity.enums.UserState;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.send.SendPhoto;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageReplyMarkup;
import org.telegram.telegrambots.meta.api.objects.*;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardRow;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.example.Util.PRODUCT_PRICES;
import static org.example.db.Datasource.*;


public class MyBot extends TelegramLongPollingBot {

    Map<Long, UserState> userState = new HashMap<>();
    Map<String, Integer> userProductQuantities = new HashMap<>();
    

    public void onUpdateReceived(Update update) {

        if (update.hasCallbackQuery()) {
            handleCallback(update.getCallbackQuery());
            return;
        }
        if (update.hasMessage()) {
            Message msg = update.getMessage();

            if (msg.hasContact()) {
                handleContact(msg);
            } else if (msg.hasText()) {

                userState.putIfAbsent(msg.getChatId(), UserState.START);
                handleMessage(msg);
            }
        }

    }

    @SneakyThrows
    private void handleCallback(CallbackQuery callbackQuery) {
        String data = callbackQuery.getData();
        Long chatId = callbackQuery.getMessage().getChatId();
        String[] parts = data.split(":");
        String action = parts[0];
        String product = parts[1];
        String key = chatId + ":" + product;
        int quantity = userProductQuantities.getOrDefault(key,
                baskets.stream()
                        .filter(b -> b.getChatId().equals(chatId) && b.getProductName().equals(product))
                        .map(Basket::getAmount).findFirst().orElse(1)
        );

        switch (action) {
            case "minus" -> {
                if (quantity > 1) quantity--;
                // else qoldirilsa 1 da qoladi
                userProductQuantities.put(key, quantity);
            }
            case "plus" -> {
                quantity++;
                userProductQuantities.put(key, quantity);
            }
            case "add" -> {
                int finalQty = quantity;
                baskets.stream()
                        .filter(b -> b.getChatId().equals(chatId) && b.getProductName().equals(product))
                        .findFirst()
                        .ifPresentOrElse(b -> b.setAmount(b.getAmount() + finalQty),
                                () -> baskets.add(new Basket(chatId, product, finalQty))
                        );


                userProductQuantities.put(key, 1);


                execute(new SendMessage(chatId.toString(),
                        "🛒 “" + product + "” savatga qo‘shildi: " + finalQty + " ta"
                ));
                return;
            }
            case "remove" -> {
                // Savatdan o'chirish
                baskets.removeIf(b ->
                        b.getChatId().equals(chatId) && b.getProductName().equals(product)
                );
                // Tasdiq xabari
                execute(new SendMessage(chatId.toString(),
                        "❌ '" + product + "' savatdan o‘chirildi"
                ));
                return;
            }
            default -> {
                return;
            }
        }

        EditMessageReplyMarkup edit = new EditMessageReplyMarkup();
        edit.setChatId(chatId.toString());
        edit.setMessageId(callbackQuery.getMessage().getMessageId());
        edit.setReplyMarkup(addInlineButtons(product, quantity));
        execute(edit);
    }

    @SneakyThrows
    public void handleMessage(Message message) {
        String firstName = message.getFrom().getFirstName();
        Long chatId = message.getChatId();
        String text = message.getText();
        SendPhoto sendPhoto = new SendPhoto();
        sendPhoto.setChatId(chatId);
        SendMessage sendMessage = new SendMessage();
        sendMessage.setChatId(chatId);

        if (text.equals("/start")) {
            startPush(sendMessage, firstName);
        } else if (text.equals("menu")) {
            if (userState.get(chatId).equals(UserState.SEND_PHONE_NUMBER)) {
                sendMessage.setText("Tanlang:");
                addButton(sendMessage, Util.menu);
                userState.put(chatId, UserState.MENU);
            } else {
                sendMessage.setText("""
                        Avval telefon raqamingizni yuboring.
                        Yordam uchun /start
                        """);
            }

        } else if (text.equals("back")) {
            if (userState.get(chatId).equals(UserState.MENU)) {
                sendMessage.setText("🛒 Asosiy Menyu");
                addButton(sendMessage, Util.mainMenu);
                userState.put(chatId, UserState.SEND_PHONE_NUMBER);
            } else if (userState.get(chatId).equals(UserState.SELECT_BURGER)) {
                sendMessage.setText("🛒 Menyu bo'limidasiz");
                addButton(sendMessage, Util.menu);
                userState.put(chatId, UserState.MENU);
            }
        } else if (text.equals("burger")) {
            sendPhoto.setPhoto(new InputFile(new File(fileName + "burgers.jpg")));
            execute(sendPhoto);
            sendMessage.setText("burgerlar:");
            addButton(sendMessage, Util.burgers);
            userState.put(chatId, UserState.SELECT_BURGER);
        } else if (text.equals("gamburger")) {
            sendPhoto.setPhoto(new InputFile(new File(fileName + "gamburger.jpg")));
            sendPhoto.setCaption("Tabiiy mol go'shtidan shirali kotlet, yangi yetilib pishgan pomidor va marinadlangan bodringning dumaloq bo'lakchalari, Aysberg salat bargi, yumshoq, dumaloq bulochkadagi qaymoqli-tomatli sous ostida shirin, qizil piyoz halqasi\n" +
                    "Narxi: 22 000 so'm");
            sendPhoto.setReplyMarkup(addInlineButtons("gamburger", 1));
            execute(sendPhoto);
            return;
        } else if (text.equals("double cheese burger")) {
            sendPhoto.setPhoto(new InputFile(new File(fileName + "doublecheeseburger.jpg")));
            sendPhoto.setCaption("Tabiiy mol go'shtidan ikkita shirali kotlet, yangi yetilib pishgan pomidor va marinadlangan bodringning dumaloq bo'lakchalari, Aysberg salat bargi, yumshoq, dumaloq bulochkadagi qaymoqli-tomatli sous ostida ikki bo'lak Chedder pishlog'i\n" +
                    "Narxi: 37 000 so'm");
            sendPhoto.setReplyMarkup(addInlineButtons("double cheese burger", 1));
            execute(sendPhoto);
            return;
        } else if (text.equals("double burger")) {
            sendPhoto.setPhoto(new InputFile(new File(fileName + "doubleburger.jpg")));
            sendPhoto.setCaption("Tabiiy mol go'shtidan ikkita shirali kotlet, yangi yetilib pishgan pomidor va marinadlangan bodringning dumaloq bo'lakchalari, Aysberg salat bargi, yumshoq bulochkadagi qaymoqli-tomatli sous ostida shirin, qizil piyoz halqasi\n" +
                    "Narxi: 33 000 so'm");
            sendPhoto.setReplyMarkup(addInlineButtons("double burger", 1));
            execute(sendPhoto);
            return;
        } // 3) Тўлиқ savat бўлими

        else if ("savat".equals(text)) {
            StringBuilder sb = new StringBuilder();
            int totalSum = 0;
            List<List<InlineKeyboardButton>> rows = new ArrayList<>();

            for (Basket b : baskets) {
                if (!b.getChatId().equals(chatId)) continue;

                int pricePer = PRODUCT_PRICES.getOrDefault(b.getProductName(), 0);
                int lineSum  = pricePer * b.getAmount();
                totalSum   += lineSum;

                // Матн сатри
                sb.append(b.getProductName())
                        .append(" — ")
                        .append(b.getAmount())
                        .append(" x ")
                        .append(pricePer)
                        .append(" = ")
                        .append(lineSum)
                        .append(" so'm\n");

                // Inline тугмаларни алоҳида қўшиш
                InlineKeyboardButton minusBtn = new InlineKeyboardButton();
                minusBtn.setText("−");
                minusBtn.setCallbackData("minus:" + b.getProductName());

                InlineKeyboardButton countBtn = new InlineKeyboardButton();
                countBtn.setText(String.valueOf(b.getAmount()));
                countBtn.setCallbackData("count");

                InlineKeyboardButton plusBtn = new InlineKeyboardButton();
                plusBtn.setText("+");
                plusBtn.setCallbackData("plus:" + b.getProductName());

                InlineKeyboardButton removeBtn = new InlineKeyboardButton();
                removeBtn.setText("❌");
                removeBtn.setCallbackData("remove:" + b.getProductName());

                InlineKeyboardButton applyBtn = new InlineKeyboardButton();
                applyBtn.setText("📥 Yangilash");
                applyBtn.setCallbackData("add:" + b.getProductName());

                // Row’га тўплаш
                List<InlineKeyboardButton> row = new ArrayList<>();
                row.add(minusBtn);
                row.add(countBtn);
                row.add(plusBtn);
                row.add(removeBtn);
                row.add(applyBtn);
                rows.add(row);
            }

            SendMessage sm = new SendMessage(chatId.toString(), "");
            if (rows.isEmpty()) {
                sm.setText("🛒 Savat bo'sh");
            } else {
                sb.append("\n🔻 Umumiy: ").append(totalSum).append(" so'm");
                sm.setText(sb.toString());

                InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
                markup.setKeyboard(rows);
                sm.setReplyMarkup(markup);
            }
            execute(sm);
            return;
        }


        try {
            execute(sendMessage);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    private void handleContact(Message message) {
        Long chatId = message.getChatId();
        SendMessage sendMessage = new SendMessage();
        sendMessage.setChatId(chatId);
        Contact contact = message.getContact();
        UserPhoneNumber phoneNumber = new UserPhoneNumber(chatId, contact.getFirstName(), contact.getPhoneNumber());
        phoneNumbers.add(phoneNumber);


        sendMessage.setText("""
                Telefon raqamingiz qabul qilindi✅
                🛒 Asosiy Menyu
                Marhamat buyurtma berishingiz mumkin!
                """);
        addButton(sendMessage, Util.mainMenu);
        userState.put(chatId, UserState.SEND_PHONE_NUMBER);
        try {
            execute(sendMessage);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    @SneakyThrows
    private void startPush(SendMessage sendMessage, String firstName) {
        sendMessage.setText("""
                %s EVOS | Доставка botiga xush kelibsiz!
                Avval telefon raqamingizni yuboring.
                """.formatted(firstName));
        var markup = new ReplyKeyboardMarkup();
        markup.setResizeKeyboard(true);
        markup.setOneTimeKeyboard(true);
        List<KeyboardRow> rows = new ArrayList<>();
        KeyboardButton button = new KeyboardButton("\uD83D\uDCF1 Telefon raqam yuborish");
        button.setRequestContact(true);
        KeyboardRow row = new KeyboardRow();
        row.add(button);
        rows.add(row);
        markup.setKeyboard(rows);
        sendMessage.setReplyMarkup(markup);
    }

    public InlineKeyboardMarkup addInlineButtons(String item, int amount) {
        InlineKeyboardMarkup inlineKeyboardMarkup = new InlineKeyboardMarkup();

        List<List<InlineKeyboardButton>> buttonList = new ArrayList<>();

        List<InlineKeyboardButton> buttons1 = new ArrayList<>();
        InlineKeyboardButton button11 = new InlineKeyboardButton();
        button11.setText("-");
        button11.setCallbackData("minus:" + item);
        InlineKeyboardButton button12 = new InlineKeyboardButton();
        button12.setText(String.valueOf(amount));
        button12.setCallbackData("count");
        InlineKeyboardButton button13 = new InlineKeyboardButton();
        button13.setText("+");
        button13.setCallbackData("plus:" + item);
        buttons1.add(button11);
        buttons1.add(button12);
        buttons1.add(button13);

        List<InlineKeyboardButton> buttons2 = new ArrayList<>();
        InlineKeyboardButton button21 = new InlineKeyboardButton();
        button21.setText("📥Savatga qo'shish");
        button21.setCallbackData("add:" + item);
        buttons2.add(button21);


        buttonList.add(buttons1);
        buttonList.add(buttons2);

        inlineKeyboardMarkup.setKeyboard(buttonList);

        return inlineKeyboardMarkup;
    }

    private void addButton(SendMessage sendMessage, String[][] buttons) {
        ReplyKeyboardMarkup replyKeyboardMarkup = new ReplyKeyboardMarkup();
        replyKeyboardMarkup.setResizeKeyboard(true);
        List<KeyboardRow> keyboardRows = new ArrayList<>();

        for (String[] button : buttons) {
            KeyboardRow row = new KeyboardRow();
            for (String s : button) {
                row.add(s);
            }
            keyboardRows.add(row);
        }
        replyKeyboardMarkup.setKeyboard(keyboardRows);
        sendMessage.setReplyMarkup(replyKeyboardMarkup);
    }

    public String getBotUsername() {
        return "@pdpevos_bot";
    }


    public String getBotToken() {
        return "7113029603:AAGRdJ_76q6aXf6Yx__aGd2T2uI16QPlN3c";
    }

    private MyBot() {
    }

    private static MyBot myBot;

    public static MyBot getInstance() {
        if (myBot == null) myBot = new MyBot();
        return myBot;
    }


}

