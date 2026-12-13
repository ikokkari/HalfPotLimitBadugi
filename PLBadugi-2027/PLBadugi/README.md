# Heads-Up Half-Pot Limit Badugi

[Badugi](https://en.wikipedia.org/wiki/Badugi) is a lowball draw poker game with four-card hands. This Java programming project was created by [Ilkka Kokkarinen](https://github.com/ikokkari) for the course [CCPS 721 Artificial Intelligence I](https://github.com/ikokkari/AI) at the Chang School of Continuing Education, Toronto Metropolitan University. Students write agents that implement the interface `PLBadugiPlayer`, and the agents meet in a round-robin tournament at the end of the course. The student who creates the winning agent receives the purely ceremonial title of "The Fastest Gun East of Mississauga".

This 2027 edition changes the game and the framework from the original version:

- **Half-pot limit.** A bet or raise may add at most half of the pot after calling, which reduces the variance and the impact of big hands.
- **Repeatable matches.** Every agent receives its own `java.util.Random` in its constructor and must use it for all its random choices. With the same seed, a tournament is always played exactly the same way.
- **Duplicate deals.** Hands are played in pairs that use the same deal with the seats swapped, so the luck of the deal mostly cancels out.
- **A fresh agent for every match.** Matches are independent of each other and are played in parallel on all processor cores.
- **Immutable cards and hands.** Agents can no longer change their cards, and cards work correctly as keys of sets and maps.
- **Example players of different levels and styles** in the package `plbadugi.players`, for students to start from and to beat.

## Building and running

Java 17 or newer is required.

```
./build.sh
java -cp out plbadugi.PLBadugiRunner                         # tournament of the example players
java -cp out plbadugi.PLBadugiRunner --watch 6 Shark Maniac  # watch six hands, every event printed
java -cp out plbadugi.PLBadugiRunner --seed 7 --hands 20000 MyAgent Shark OddsCalculator
```

Agent names without a package are looked up in the package `plbadugi.players`.

## Example players

| Player | Level | Style |
| --- | --- | --- |
| `CallingStation` | 1 | Never bets, never folds. |
| `Rock` | 2 | Tight and passive, a few fixed rules. |
| `Maniac` | 2 | Loose and aggressive, bluffs at random. |
| `RLPlayer` | 3 | Reinforcement learning tables from the old full-pot version, frozen. Its data is in `tt.gz`. |
| `OddsCalculator` | 3 | Monte Carlo estimate of winning against the pot odds. |
| `Shark` | 4 | The same estimate, calibrated against the opponent during the match, plus bluffing. |

The class `BadugiTools` contains the standard drawing policy and the Monte Carlo estimate of winning shared by the example players.

## License

All source code is released under the GNU General Public License v3. All students and teachers of artificial intelligence are welcome to use and adapt this game for their own courses.
