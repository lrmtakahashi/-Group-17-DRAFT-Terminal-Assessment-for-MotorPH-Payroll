package com.mycompany.ta_motorph_payroll_system;

/**
 *
 * @author Group 17
 */


import java.io.BufferedReader;
import java.io.FileReader;
import java.time.Duration;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

/**
 * TA_MotorPH_Payroll_System
 * * A procedural payroll management system for MotorPH.
 * Handles employee details and attendance records from CSV files.
 * * CSV STRUCTURE (Employee Details):
 * [0] Emp # | [1] Last Name | [2] First Name | [3] Birthday | [18] Hourly Rate
 */
public class TA_MotorPH_Payroll_System {

    // --- SYSTEM CONSTANTS ---
    private static final String EMP_FILE = "MotorPH_Employee Data - Employee Details.csv";
    private static final String ATT_FILE = "MotorPH_Employee Data - Attendance Record.csv";
    
    // Time-tracking constants (Military Time)
    private static final LocalTime SHIFT_START = LocalTime.of(8, 0);
    private static final LocalTime GRACE_PERIOD_CUTOFF = LocalTime.of(8, 10);
    private static final LocalTime SHIFT_END = LocalTime.of(17, 0);
    
    private static final int LUNCH_DURATION_MINUTES = 60;
    private static final double MAX_WORK_HOURS_PER_DAY = 8.0;

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);

        System.out.println("----- WELCOME TO MOTORPH PAYROLL -----");
        System.out.print("Enter Username: ");
        String inputUser = scanner.nextLine();
        System.out.print("Enter Password: ");
        String inputPass = scanner.nextLine();

        // Security check: Only specific roles and password '12345' are allowed
        if (!inputPass.equals("12345") || (!inputUser.equals("employee") && !inputUser.equals("payroll_staff"))) {
            System.out.println("Incorrect username and/or password.");
            return;
        }

        // Branching based on user access level
        if (inputUser.equals("employee")) {
            runEmployeeMenu(scanner);
        } else {
            runStaffMenu(scanner);
        }
        
        scanner.close(); // Closed only once at the end of execution
    }

    // --- MENU HANDLERS ---
    /**
     * Handles the limited-access menu for employees. Only allows viewing
     * personal details without full payroll processing.
     */
    private static void runEmployeeMenu(Scanner scanner) {
        System.out.println("\n[Employee Menu]");
        System.out.println("1. View My Details");
        System.out.println("2. Exit");
        System.out.print("Choice: ");

        // Read input and check if user wants to view details
        if (scanner.nextLine().equals("1")) {
            System.out.print("Enter Employee #: ");
            // Pass 'true' to isViewOnly to restrict access to payroll calculations
            processPayrollData(scanner.nextLine(), true);
        }
    }

    /**
     * Handles the administrative menu for payroll staff. Allows for full
     * payroll processing of specific or all employee records.
     */
    private static void runStaffMenu(Scanner scanner) {
        System.out.println("\n[Payroll Staff Menu]");
        System.out.println("1. Process Payroll Records");
        System.out.println("2. Exit");
        System.out.print("Choice: ");

        // Navigate to payroll processing options
        if (scanner.nextLine().equals("1")) {
            System.out.println("\n1. Single Employee\n2. All Employees");
            System.out.print("Choice: ");
            String subChoice = scanner.nextLine();

            // Logic branch to determine if we process a specific ID or the entire file
            if (subChoice.equals("1")) {
                System.out.print("Enter Employee #: ");
                processPayrollData(scanner.nextLine(), false);
            } else if (subChoice.equals("2")) {
                // "ALL" keyword triggers the file-wide processing loop
                processPayrollData("ALL", false);
            }
        }
    }

    // ==========================================
    // --- DEDUCTION METHODS ---
    // ==========================================

    /**
     * Calculates SSS contribution using the step-increment table.
     */
    public static double computeSSS(double monthlyGross) {
        if (monthlyGross < 3250) {
            return 135.0;
        }
        if (monthlyGross >= 24750) {
            return 1125.0;
        }

        // The SSS bracket table increments at the start of each bracket
        int stepCount = (int) ((monthlyGross - 3250) / 500) + 1;
        return 135.0 + (stepCount * 22.50);
    }

    /**
     * Calculates PhilHealth contribution (3% premium split 50/50).
     */
    public static double computePhilHealth(double monthlyGross) {
        double salaryBase = (monthlyGross <= 10000) ? 10000 : (monthlyGross >= 60000) ? 60000 : monthlyGross;
        return (salaryBase * 0.03) / 2;
    }

    /**
     * Calculates Pag-IBIG based on monthly salary thresholds from given bracket.
     */
    public static double computePagIbig(double monthlyGross) {
        // 1,000 to 1,500 is 1%
        if (monthlyGross >= 1000 && monthlyGross <= 1500) {
            return monthlyGross * 0.01;
        } // Over 1,500 is 2%, capped at 100.0
        else if (monthlyGross > 1500) {
            double contribution = monthlyGross * 0.02;
            return (contribution > 100.0) ? 100.0 : contribution;
        }
        return 0;
    }

    /**
     * Calculates Monthly Income Tax
     * Thresholds: 20,833, 33,333, 66,667, 166,667, and 666,667.
     */
    public static double computeIncomeTax(double taxableIncome) {
        // Bracket 1: 20,832 and below -> No withholding tax
        if (taxableIncome < 20833) {
            return 0;
        } // Bracket 2: 20,833 to below 33,333 -> 20% in excess of 20,833
        else if (taxableIncome < 33333) {
            return (taxableIncome - 20833) * 0.20;
        } // Bracket 3: 33,333 to below 66,667 -> 2,500 plus 25% in excess of 33,333
        else if (taxableIncome < 66667) {
            return 2500 + (taxableIncome - 33333) * 0.25;
        } // Bracket 4: 66,667 to below 166,667 -> 10,833 plus 30% in excess of 66,667
        else if (taxableIncome < 166667) {
            return 10833 + (taxableIncome - 66667) * 0.30;
        } // Bracket 5: 166,667 to below 666,667 -> 40,833.33 plus 32% in excess over 166,667
        else if (taxableIncome < 666667) {
            return 40833.33 + (taxableIncome - 166667) * 0.32;
        } // Bracket 6: 666,667 and above -> 200,833.33 plus 35% in excess over 666,667
        else {
            return 200833.33 + (taxableIncome - 666667) * 0.35;
        }
    }

    // ==========================================
    // --- PAYROLL DATA PROCESSING ---
    // ==========================================

    /**
     * Orchestrates the search for employee records and data output.
     */
    public static void processPayrollData(String targetId, boolean isViewOnly) {
        try (BufferedReader empReader = new BufferedReader(new FileReader(EMP_FILE))) {
            empReader.readLine(); // Skip CSV Header
            String line;
            boolean isAnyEmployeeFound = false;

            while ((line = empReader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                String[] empDetails = parseCSVLine(line);

                // Filter to find specific ID or process 'ALL'
                if (!targetId.equals("ALL") && !empDetails[0].equals(targetId)) continue;
                isAnyEmployeeFound = true;

                printEmployeeHeader(empDetails);
                
                if (!isViewOnly) {
                    processAttendance(empDetails);
                }

                if (!targetId.equals("ALL")) break;
            }
            
            // Validation: Error message if the target ID was never found in the file
            if (!isAnyEmployeeFound) {
                System.out.println("Invalid Employee ID. No record matches the input provided.");
            }
            
        } catch (Exception e) {
            System.err.println("Critical System Error: " + e.getMessage());
        }
    }

    /**
     * Efficiently parses attendance file and allocates hours to month/cutoff buckets.
     */
    private static void processAttendance(String[] empDetails) {
        DateTimeFormatter tFormat = DateTimeFormatter.ofPattern("H:mm");
        double hourlyRate = Double.parseDouble(empDetails[18].replace(",", ""));
        
        // 2D Array: Rows = 12 months, Cols = [0] 1st Cutoff, [1] 2nd Cutoff
        double[][] accumulatedHours = new double[13][2];

        try (BufferedReader attReader = new BufferedReader(new FileReader(ATT_FILE))) {
            attReader.readLine(); // Skip Header
            String line;
            while ((line = attReader.readLine()) != null) {
                String[] attRecord = parseCSVLine(line);
                if (attRecord.length < 6 || !attRecord[0].equals(empDetails[0])) continue;

                // Date is assumed at index [3] in format MM/DD/YYYY
                String[] dateTokens = attRecord[3].split("/");
                int month = Integer.parseInt(dateTokens[0]);
                int day = Integer.parseInt(dateTokens[1]);

                double dailyHours = calculateWorkHours(LocalTime.parse(attRecord[4], tFormat), 
                                                      LocalTime.parse(attRecord[5], tFormat));
                
                if (day <= 15) accumulatedHours[month][0] += dailyHours;
                else accumulatedHours[month][1] += dailyHours;
            }
        } catch (Exception e) { /* Row skip logic for malformed data */ }

        // Mandatory reporting period: June (6) to December (12)
        for (int m = 6; m <= 12; m++) {
            printPayrollResult(m, accumulatedHours[m][0], accumulatedHours[m][1], hourlyRate);
        }
    }

    /**
     * Logical display for monthly totals including deductions.
     */
    private static void printPayrollResult(int month, double h1, double h2, double rate) {
        String monthName = YearMonth.of(2024, month).getMonth().name();
        double gross1 = h1 * rate;
        double gross2 = h2 * rate;
        double monthlyGross = gross1 + gross2;

        // Requirement: Compute combined gross before applying deductions
        double sssDed = computeSSS(monthlyGross);
        double phDed = computePhilHealth(monthlyGross);
        double piDed = computePagIbig(monthlyGross);
        double netTaxable = monthlyGross - (sssDed + phDed + piDed);
        double taxDed = computeIncomeTax(netTaxable);
        double totaldeductions = sssDed + phDed + piDed + taxDed;
        
        double netSalary = monthlyGross - (sssDed + phDed + piDed + taxDed);

        System.out.println("      ------ " + monthName + " 2024 " + "PAYSLIP" + " ------");
        System.out.println("1st Cutoff: " + monthName + " 1 to 15 " + "| Hours Worked: " + h1 + " | Gross Salary: " + gross1);
        System.out.println("2nd Cutoff: "  + monthName + " 16 to END OF MONTH" + "| Hours Worked: " + h2 + " | Gross Salary: " + gross2);
        System.out.println("      ------ MONTHLY GOVERNMENT DEDUCTIONS ---");
        System.out.println("SSS: " + sssDed + " | PhilHealth: " + phDed + " | Pag-IBIG: " + piDed + " | Income Tax: " + taxDed);
        System.out.println("TOTAL DEDUCTIONS: " + totaldeductions);
        System.out.println("MONTHLY NET PAY: " + netSalary);
        System.out.println("===================================");
    }

    /**
     * Logic for Daily Work Hour Calculation:
     * - Only counts hours within 8:00 AM and 5:00 PM.
     * - 10-minute grace period (8:01-8:10) ignores lateness if logout is 5:00 PM.
     * - Subtracts 1 hour for lunch break.
     */
    public static double calculateWorkHours(LocalTime login, LocalTime logout) {
        // Enforce Shift End Cutoff
        if (logout.isAfter(SHIFT_END)) logout = SHIFT_END;
        
        // Align login to Start of Shift if employee arrived early
        LocalTime effectiveLogin = login.isBefore(SHIFT_START) ? SHIFT_START : login;
        
        long workedMinutes = Duration.between(effectiveLogin, logout).toMinutes();
        
        // Deduct Lunch hour
        if (workedMinutes > LUNCH_DURATION_MINUTES) workedMinutes -= LUNCH_DURATION_MINUTES;
        else return 0; // Worked less than an hour
        
        double hoursDecimal = workedMinutes / 60.0;
        
        // Grace Period Exception: If login is 8:10 or earlier and logout is 5:00
        if (!login.isAfter(GRACE_PERIOD_CUTOFF) && logout.equals(SHIFT_END)) return MAX_WORK_HOURS_PER_DAY;
        
        // Cap at 8 hours (No extra/overtime included)
        return (hoursDecimal > 8.0) ? 8.0 : hoursDecimal;
    }

    // --- UTILITIES ---

    private static void printEmployeeHeader(String[] details) {
        System.out.println("\n===================================");
        System.out.println("Employee #   : " + details[0]);
        System.out.println("Full Name    : " + details[2] + " " + details[1]);
        System.out.println("Birthday     : " + details[3]);
        System.out.println("===================================");
    }

    /**
     * Parses a CSV line while correctly ignoring commas inside double-quoted values (e.g., addresses).
     */
    public static String[] parseCSVLine(String line) {
        List<String> columns = new ArrayList<>();
        StringBuilder currentToken = new StringBuilder();
        boolean isInsideQuotes = false;
        
        for (char character : line.toCharArray()) {
            if (character == '\"') {
                isInsideQuotes = !isInsideQuotes;
            } else if (character == ',' && !isInsideQuotes) {
                columns.add(currentToken.toString().trim());
                currentToken.setLength(0);
            } else {
                currentToken.append(character);
            }
        }
        columns.add(currentToken.toString().trim());
        return columns.toArray(new String[0]);
    }
}