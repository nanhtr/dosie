package vn.dosie.ex2;

import android.content.Context;

import java.lang.reflect.Array;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * Do cac thong so xe qua thu vien Android Automotive (android.car) bang reflection.
 * CHI DOC: khong goi bat ky ham set/dieu khien nao.
 *
 * Dung reflection de app van bien dich va chay duoc tren may khong co android.car
 * (khi do chi bao "khong co thu vien xe").
 */
final class CarProbe {

    /** Ten cac dich vu xe cua Android Automotive, thu lan luot de xem xe co nhung gi. */
    private static final String[] MANAGER_NAMES = {
            "property", "info", "hvac", "cabin", "sensor", "power", "audio",
            "uxrestriction", "drivingstate", "package", "app_focus", "car_navigation_service",
            "projection", "diagnostic", "vendor_extension", "car_media", "occupant_awareness",
            "car_watchdog", "car_telemetry_service", "evs_service", "cluster_service"
    };

    private CarProbe() {
    }

    static final class PropertyInfo {
        int id;
        String name;
        String access;
        String changeMode;
        String type;
        int[] areaIds;
        final List<String> values = new ArrayList<>();
        boolean vendor;
    }

    static final class Result {
        boolean libraryPresent;
        boolean connected;
        String error;
        final List<String> managers = new ArrayList<>();
        final List<String> carInfo = new ArrayList<>();
        final List<PropertyInfo> properties = new ArrayList<>();
    }

    static Result run(Context context) {
        Result r = new Result();
        Class<?> carCls;
        try {
            carCls = Class.forName("android.car.Car");
            r.libraryPresent = true;
        } catch (Throwable t) {
            r.error = "Khong co thu vien android.car tren thiet bi nay (" + t.getClass().getSimpleName() + ")";
            return r;
        }

        Object car = null;
        try {
            car = connect(carCls, context);
            if (car == null) {
                r.error = "Khong ket noi duoc dich vu xe (Car.createCar tra ve null)";
                return r;
            }
            r.connected = true;

            for (String name : MANAGER_NAMES) {
                try {
                    Object m = carCls.getMethod("getCarManager", String.class).invoke(car, name);
                    r.managers.add(name + " -> " + (m == null ? "(khong co)" : m.getClass().getName()));
                } catch (Throwable t) {
                    r.managers.add(name + " -> loi: " + describe(t));
                }
            }

            readCarInfo(carCls, car, r);
            readProperties(carCls, car, r);
        } catch (Throwable t) {
            r.error = "Loi khi do: " + describe(t);
        } finally {
            if (car != null) {
                try {
                    carCls.getMethod("disconnect").invoke(car);
                } catch (Throwable ignored) {
                }
            }
        }
        return r;
    }

    private static Object connect(Class<?> carCls, Context context) throws Exception {
        try {
            // Android 10+ : tra ve Car da ket noi (cho dong bo).
            Method m = carCls.getMethod("createCar", Context.class);
            return m.invoke(null, context);
        } catch (NoSuchMethodException e) {
            // Ban cu: createCar(Context, ServiceConnection) roi connect().
            Method m = carCls.getMethod("createCar", Context.class, android.content.ServiceConnection.class);
            Object car = m.invoke(null, context, null);
            if (car != null) {
                carCls.getMethod("connect").invoke(car);
                Thread.sleep(1500);
            }
            return car;
        }
    }

    private static void readCarInfo(Class<?> carCls, Object car, Result r) {
        try {
            Object info = carCls.getMethod("getCarManager", String.class).invoke(car, "info");
            if (info == null) {
                return;
            }
            Method[] methods = info.getClass().getMethods();
            Arrays.sort(methods, (a, b) -> a.getName().compareTo(b.getName()));
            for (Method m : methods) {
                String n = m.getName();
                if (m.getParameterCount() != 0 || Modifier.isStatic(m.getModifiers())) {
                    continue;
                }
                if (!(n.startsWith("get") || n.startsWith("is"))) {
                    continue;
                }
                if (n.equals("getClass") || n.equals("getCarServiceBinder")) {
                    continue;
                }
                try {
                    Object v = m.invoke(info);
                    String s = format(v);
                    if (n.toLowerCase(Locale.ROOT).contains("vin")) {
                        s = Report.maskId(s);
                    }
                    r.carInfo.add(n + " = " + s);
                } catch (Throwable t) {
                    r.carInfo.add(n + " = loi: " + describe(t));
                }
            }
        } catch (Throwable t) {
            r.carInfo.add("loi: " + describe(t));
        }
    }

    private static void readProperties(Class<?> carCls, Object car, Result r) throws Exception {
        Object mgr = carCls.getMethod("getCarManager", String.class).invoke(car, "property");
        if (mgr == null) {
            return;
        }
        Object list = mgr.getClass().getMethod("getPropertyList").invoke(mgr);
        if (!(list instanceof Collection)) {
            return;
        }

        Method idsToString = null;
        try {
            idsToString = Class.forName("android.car.VehiclePropertyIds").getMethod("toString", int.class);
        } catch (Throwable ignored) {
        }

        Method getProperty = null;
        for (Method m : mgr.getClass().getMethods()) {
            if (m.getName().equals("getProperty") && m.getParameterCount() == 2
                    && m.getParameterTypes()[0] == int.class && m.getParameterTypes()[1] == int.class) {
                getProperty = m;
                break;
            }
        }

        for (Object cfg : (Collection<?>) list) {
            PropertyInfo p = new PropertyInfo();
            try {
                p.id = (Integer) cfg.getClass().getMethod("getPropertyId").invoke(cfg);
                p.vendor = (p.id & 0xf0000000) == 0x20000000;
                p.name = idsToString != null ? String.valueOf(idsToString.invoke(null, p.id)) : null;
                if (p.name == null || p.name.isEmpty()) {
                    p.name = String.format(Locale.ROOT, "0x%08x", p.id);
                }
                p.access = accessName(callInt(cfg, "getAccess"));
                p.changeMode = changeModeName(callInt(cfg, "getChangeMode"));
                Object type = callOrNull(cfg, "getPropertyType");
                p.type = type instanceof Class ? ((Class<?>) type).getSimpleName() : String.valueOf(type);
                Object areas = callOrNull(cfg, "getAreaIds");
                p.areaIds = areas instanceof int[] ? (int[]) areas : new int[]{0};
                if (p.areaIds.length == 0) {
                    p.areaIds = new int[]{0};
                }
            } catch (Throwable t) {
                p.name = "(khong doc duoc cau hinh: " + describe(t) + ")";
                r.properties.add(p);
                continue;
            }

            boolean readable = p.access.contains("READ");
            for (int area : p.areaIds) {
                String areaLabel = p.areaIds.length > 1 || area != 0
                        ? String.format(Locale.ROOT, "[vung 0x%x] ", area) : "";
                if (!readable || getProperty == null) {
                    p.values.add(areaLabel + "(khong doc: chi ghi)");
                    continue;
                }
                try {
                    Object val = getProperty.invoke(mgr, p.id, area);
                    p.values.add(areaLabel + formatPropertyValue(val, p.name));
                } catch (Throwable t) {
                    p.values.add(areaLabel + "loi: " + describe(t));
                }
            }
            r.properties.add(p);
        }
        r.properties.sort((a, b) -> {
            if (a.vendor != b.vendor) {
                return a.vendor ? 1 : -1;
            }
            return String.valueOf(a.name).compareTo(String.valueOf(b.name));
        });
    }

    private static String formatPropertyValue(Object carPropertyValue, String name) {
        if (carPropertyValue == null) {
            return "null";
        }
        Object value = callOrNull(carPropertyValue, "getValue");
        Object status = callOrNull(carPropertyValue, "getStatus");
        String s = format(value);
        String upper = name == null ? "" : name.toUpperCase(Locale.ROOT);
        if (upper.contains("VIN")) {
            s = Report.maskId(s);
        }
        if (status instanceof Integer && (Integer) status != 0) {
            s += "  (trang thai " + statusName((Integer) status) + ")";
        }
        return s;
    }

    static String format(Object v) {
        if (v == null) {
            return "null";
        }
        if (v.getClass().isArray()) {
            int n = Array.getLength(v);
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < n && i < 64; i++) {
                if (i > 0) {
                    sb.append(", ");
                }
                sb.append(format(Array.get(v, i)));
            }
            if (n > 64) {
                sb.append(", ... (").append(n).append(" phan tu)");
            }
            return sb.append(']').toString();
        }
        return String.valueOf(v);
    }

    private static int callInt(Object o, String method) {
        Object v = callOrNull(o, method);
        return v instanceof Integer ? (Integer) v : -1;
    }

    private static Object callOrNull(Object o, String method) {
        try {
            return o.getClass().getMethod(method).invoke(o);
        } catch (Throwable t) {
            return null;
        }
    }

    static String describe(Throwable t) {
        Throwable c = t;
        while ((c instanceof java.lang.reflect.InvocationTargetException) && c.getCause() != null) {
            c = c.getCause();
        }
        String msg = c.getMessage();
        if (msg != null && msg.length() > 160) {
            msg = msg.substring(0, 160) + "...";
        }
        return c.getClass().getSimpleName() + (msg == null ? "" : ": " + msg);
    }

    private static String accessName(int a) {
        switch (a) {
            case 0: return "NONE";
            case 1: return "READ";
            case 2: return "WRITE";
            case 3: return "READ_WRITE";
            default: return "?" + a;
        }
    }

    private static String changeModeName(int m) {
        switch (m) {
            case 0: return "STATIC";
            case 1: return "ON_CHANGE";
            case 2: return "CONTINUOUS";
            default: return "?" + m;
        }
    }

    private static String statusName(int s) {
        switch (s) {
            case 1: return "UNAVAILABLE";
            case 2: return "ERROR";
            default: return String.valueOf(s);
        }
    }
}
