using Quickify.Api.Models;

namespace Quickify.Api.Data;

/// <summary>
/// Seed data for service categories (applied via EF Core HasData in the initial migration).
/// Each category carries its structured intake questions (UD1) as JSON, which the app renders
/// as a dynamic form instead of relying on free text alone.
/// Question types: "yesno", "select" (with options) and "text".
/// </summary>
public static class CategorySeed
{
    public static ServiceCategory[] Categories =>
    [
        new ServiceCategory
        {
            Id = "plumbing", Name = "Plumbing", IconKey = "ic_plumbing", SortOrder = 1,
            IsRegulated = true, RegulatoryBody = "IOPSA",
            IntakeQuestionsJson = """
            [
              {"key":"water_flowing","label":"Is water actively flowing?","type":"yesno","required":true},
              {"key":"mains_shut_off","label":"Have you shut off the water mains?","type":"yesno","required":true},
              {"key":"problem_area","label":"Where is the problem?","type":"select","options":["Geyser","Bathroom","Kitchen","Outside / garden","Other"],"required":true}
            ]
            """
        },
        new ServiceCategory
        {
            Id = "electrical", Name = "Electrical", IconKey = "ic_electrical", SortOrder = 2,
            IsRegulated = true, RegulatoryBody = "ECB",
            IntakeQuestionsJson = """
            [
              {"key":"power_out","label":"Is the whole property without power?","type":"yesno","required":true},
              {"key":"keeps_tripping","label":"Does the DB board keep tripping?","type":"yesno","required":true},
              {"key":"burning_smell","label":"Any burning smell or sparks?","type":"yesno","required":true}
            ]
            """
        },
        new ServiceCategory
        {
            Id = "locksmith", Name = "Locksmith", IconKey = "ic_locksmith", SortOrder = 3,
            IsRegulated = false,
            IntakeQuestionsJson = """
            [
              {"key":"locked_out","label":"Are you locked out right now?","type":"yesno","required":true},
              {"key":"lock_type","label":"What needs attention?","type":"select","options":["Front door","Security gate","Car","Safe","Other"],"required":true}
            ]
            """
        },
        new ServiceCategory
        {
            Id = "vehicle", Name = "Vehicle & Roadside", IconKey = "ic_vehicle", SortOrder = 4,
            IsRegulated = false,
            IntakeQuestionsJson = """
            [
              {"key":"issue","label":"What's wrong?","type":"select","options":["Won't start / battery","Flat tyre","Out of fuel","Keys locked inside","Other"],"required":true},
              {"key":"vehicle_location","label":"Where is the vehicle?","type":"select","options":["At home","Roadside","Parking lot"],"required":true},
              {"key":"make_model","label":"Vehicle make and model","type":"text","required":false}
            ]
            """
        },
        new ServiceCategory
        {
            Id = "aircon", Name = "Aircon & Refrigeration", IconKey = "ic_aircon", SortOrder = 5,
            IsRegulated = false,
            IntakeQuestionsJson = """
            [
              {"key":"unit_type","label":"What type of unit?","type":"select","options":["Split aircon","Fridge / freezer","Cold room","Other"],"required":true},
              {"key":"not_cooling","label":"Has it stopped cooling?","type":"yesno","required":true},
              {"key":"leaking","label":"Is it leaking water?","type":"yesno","required":false}
            ]
            """
        },
        new ServiceCategory
        {
            Id = "security", Name = "Alarm & Security", IconKey = "ic_security", SortOrder = 6,
            IsRegulated = true, RegulatoryBody = "PSIRA",
            IntakeQuestionsJson = """
            [
              {"key":"system_type","label":"Which system?","type":"select","options":["Alarm","Electric fence","Gate motor","CCTV","Intercom"],"required":true},
              {"key":"false_triggering","label":"Is it triggering falsely?","type":"yesno","required":false}
            ]
            """
        },
        new ServiceCategory
        {
            Id = "gas", Name = "Gas", IconKey = "ic_gas", SortOrder = 7,
            IsRegulated = true, RegulatoryBody = "SAQCC Gas",
            IntakeQuestionsJson = """
            [
              {"key":"gas_smell","label":"Can you smell gas?","type":"yesno","required":true},
              {"key":"appliance","label":"Which appliance?","type":"select","options":["Stove / hob","Geyser","Heater","Braai","Other"],"required":true},
              {"key":"coc_needed","label":"Do you need a Certificate of Conformity?","type":"yesno","required":false}
            ]
            """
        },
        new ServiceCategory
        {
            Id = "handyman", Name = "Handyman", IconKey = "ic_handyman", SortOrder = 8,
            IsRegulated = false,
            IntakeQuestionsJson = """
            [
              {"key":"task_type","label":"What kind of job?","type":"select","options":["Mounting / hanging","Furniture assembly","Door / window repair","General repair","Other"],"required":true},
              {"key":"materials_supplied","label":"Will you supply the materials?","type":"yesno","required":false}
            ]
            """
        },
        new ServiceCategory
        {
            Id = "painting", Name = "Painting", IconKey = "ic_painting", SortOrder = 9,
            IsRegulated = false,
            IntakeQuestionsJson = """
            [
              {"key":"area","label":"What needs painting?","type":"select","options":["Interior room","Exterior wall","Roof","Other"],"required":true},
              {"key":"approx_size","label":"Approximate size (e.g. 2 rooms, 40 m²)","type":"text","required":false}
            ]
            """
        }
    ];
}