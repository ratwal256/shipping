package dk.nuuday.smrbo.shipping.utils;

import dk.nuuday.smrbo.shipping.model.shipment.SerialDetails;
import dk.nuuday.smrbo.shipping.model.shipment.SerialDetailsType;

public class SerialDetailUtils {

    private SerialDetailUtils() {
        // private constructor to hide implicit public one
    }

    public static SerialDetails getSerialDetails(final String serialNumber) {
        var serialType = getSerialType(serialNumber);

        return SerialDetails.builder()
            .type(serialType)
            .value(serialNumber)
            .build();
    }

    public static SerialDetailsType getSerialType(final String serialNumber) {
        if (isValidImei(serialNumber)) {
            return SerialDetailsType.IMEI;
        }
        if (isValidIcc(serialNumber)) {
            return SerialDetailsType.ICCID;
        }
        if (serialNumber.matches("^([0-9A-Fa-f]{2}[:-]){5}([0-9A-Fa-f]{2})$")) {
            return SerialDetailsType.MAC_ADDRESS;
        }
        return SerialDetailsType.SERIALNO;
    }

    public static boolean isValidIcc(final String iccNumber) {
        // check if length is between 18 and 22 long
        if (iccNumber.length() < 18 || iccNumber.length() > 22) {
            return false;
        }
        // check if ICC only contains digits
        if (!iccNumber.matches("\\d+")) {
            return false;
        }
        // check if ICC starts with 8945
        if (!"8945".equals(iccNumber.substring(0, 4))) {
            return false;
        }
        // the last digit is the checksum
        int checkSum = iccNumber.charAt(iccNumber.length() - 1) - '0';

        // go through each number and double every second number
        boolean isSecond = false;
        int sum = 0;
        int parity = iccNumber.length() % 2;
        for (int i = iccNumber.length() - 2; i >= 0; i--) {
            int digit = iccNumber.charAt(i) - '0';

            if (i % 2 == parity) {
                digit = digit * 2;
            }
            if (digit > 9) {
                digit -= 9;
            }
            sum += digit;

            isSecond = !isSecond;
        }
        int calculatedCheckSum = sum % 10 == 0 ? 0 : 10 - sum % 10;

        return calculatedCheckSum == checkSum;
    }

    public static boolean isValidImei(final String imeiNumber) {
        // Check if IMEI number is 15 digits long
        if (imeiNumber.length() != 15) {
            return false;
        }

        // Check if IMEI number contains only digits
        if (!imeiNumber.matches("\\d+")) {
            return false;
        }

        int last = imeiNumber.charAt(14) - 48;

        int curr;
        int sum = 0;
        for (int i = 0; i < 14; i++) {
            curr = imeiNumber.charAt(i) - 48;
            if (i % 2 != 0) {
                curr = 2 * curr;
                if (curr > 9) {
                    curr = (curr / 10) + (curr - 10);
                }
                sum += curr;
            } else {
                sum += curr;
            }

        }

        int round = sum % 10 == 0 ? sum : ((sum / 10 + 1) * 10);

        return (round - sum == last);
    }
}
