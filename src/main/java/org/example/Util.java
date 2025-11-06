package org.example;

import java.util.Map;

public interface Util {

    String[][] mainMenu = {
            {"menu"},
            {"savat"},

    };
    String[][] menu = {
            {"burger",},
            {"back"}
    };
    String[][] burgers = {
            {"gamburger","double cheese burger"},
            {"double burger","back"},
    };
    Map<String, Integer> PRODUCT_PRICES = Map.of(
            "gamburger", 22000,
            "double burger", 33000,
            "double cheese burger", 37000
            // kerak bo‘lsa boshqa mahsulotlar...
    );


}

