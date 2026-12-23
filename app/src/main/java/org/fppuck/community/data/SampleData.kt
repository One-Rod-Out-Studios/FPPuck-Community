package org.fppuck.community.data

import org.fppuck.community.R

val sampleGames = listOf(
    HockeyGame(
        status = GameStatus.LIVE,
        time = "3rd • 12:48",
        awayTeam = "Carolina Thunderbirds",
        awayScore = 3,
        homeTeam = "Roanoke Rail Yard Dawgs",
        homeScore = 2
    ),

    HockeyGame(
        status = GameStatus.FINAL,
        awayTeam = "Pensacola Ice Flyers",
        awayScore = 5,
        homeTeam = "Birmingham Bulls",
        homeScore = 1
    ),

    HockeyGame(
        status = GameStatus.FINAL_OT,
        awayTeam = "Huntsville Havoc",
        awayScore = 4,
        homeTeam = "Macon Mayhem",
        homeScore = 3
    ),

    HockeyGame(
        status = GameStatus.UPCOMING,
        time = "7:00 PM",
        awayTeam = "Spokane Braves",
        homeTeam = "Quad City Storm"
    )
)

val sampleStandings = listOf(
    TeamStanding(
        rank = 1,
        teamName = "Roanoke Rail Yard Dawgs",
        gamesPlayed = 6,
        wins = 5,
        losses = 1,
        overtimeLosses = 0,
        points = 10
    ),

    TeamStanding(
        rank = 2,
        teamName = "Pensacola Ice Flyers",
        gamesPlayed = 6,
        wins = 4,
        losses = 2,
        overtimeLosses = 0,
        points = 8
    ),

    TeamStanding(
        rank = 3,
        teamName = "Huntsville Havoc",
        gamesPlayed = 6,
        wins = 4,
        losses = 2,
        overtimeLosses = 0,
        points = 8
    ),

    TeamStanding(
        rank = 4,
        teamName = "Macon Mayhem",
        gamesPlayed = 6,
        wins = 3,
        losses = 3,
        overtimeLosses = 0,
        points = 6
    ),

    TeamStanding(
        rank = 5,
        teamName = "Fayetteville Marksmen",
        gamesPlayed = 6,
        wins = 2,
        losses = 3,
        overtimeLosses = 1,
        points = 5
    ),

    TeamStanding(
        rank = 6,
        teamName = "Birmingham Bulls",
        gamesPlayed = 6,
        wins = 2,
        losses = 4,
        overtimeLosses = 0,
        points = 4
    )
)

val sampleTeams = listOf(

    Team(
        name = "Black Bears",
        city = "Binghamton",
        abbreviation = "BBB",
        logoRes = R.drawable.team_placeholder
    ),

    Team(
        name = "Hat Tricks",
        city = "Danbury",
        abbreviation = "DHT",
        logoRes = R.drawable.team_placeholder
    ),

    Team(
        name = "Bobcats",
        city = "Blue Ridge",
        abbreviation = "BRB",
        logoRes = R.drawable.team_placeholder
    ),

    Team(
        name = "Thunderbirds",
        city = "Twin City",
        abbreviation = "TCT",
        logoRes = R.drawable.team_placeholder
    ),

    Team(
        name = "Sentinels",
        city = "Indiana",
        abbreviation = "IND",
        logoRes = R.drawable.team_placeholder
    ),

    Team(
        name = "Rockers",
        city = "Motor City",
        abbreviation = "MCR",
        logoRes = R.drawable.team_placeholder
    ),

    Team(
        name = "Prowlers",
        city = "Port Huron",
        abbreviation = "PHP",
        logoRes = R.drawable.team_placeholder
    ),

    Team(
        name = "Wolves",
        city = "Watertown",
        abbreviation = "WTW",
        logoRes = R.drawable.team_placeholder
    ),

    Team(
        name = "Monarchs",
        city = "Mid-South",
        abbreviation = "MSM",
        logoRes = R.drawable.team_placeholder
    ),

    Team(
        name = "Moccasins",
        city = "Monroe",
        abbreviation = "MRM",
        logoRes = R.drawable.team_placeholder
    ),

    Team(
        name = "Kingfish",
        city = "Baton Rouge",
        abbreviation = "BKF",
        logoRes = R.drawable.team_placeholder
    ),

    Team(
        name = "River Dragons",
        city = "Columbus",
        abbreviation = "CRD",
        logoRes = R.drawable.team_placeholder
    ),

    Team(
        name = "Northern Lights",
        city = "Minnesota",
        abbreviation = "MNL",
        logoRes = R.drawable.team_placeholder
    ),

    Team(
        name = "Scarecrows",
        city = "Topeka",
        abbreviation = "TOP",
        logoRes = R.drawable.team_placeholder
    ),

    Team(
        name = "Thunder",
        city = "Stockton",
        abbreviation = "SCK",
        logoRes = R.drawable.team_placeholder
    ),

    Team(
        name = "Falcons",
        city = "Fresno",
        abbreviation = "FRF",
        logoRes = R.drawable.team_placeholder
    ),

    Team(
        name = "Shock",
        city = "Oceanside",
        abbreviation = "OCS",
        logoRes = R.drawable.team_placeholder
    )
)