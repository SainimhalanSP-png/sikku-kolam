Live Application: sikku-kolam.onrender.com

# Sikku சிக்கு

A notebook for sikku kolams, the ones where a line loops around a grid of dots. A photograph keeps the finished
kolam. It doesn't keep where the hand started, which way the line went round the dots, or where the kolam is from.
This site does.

It is a student project for Amrita Darshanam, the Indian Knowledge Systems programme at Amrita Vishwa Vidyapeetham,
Chennai.

## Starting it

On Windows, open `run.bat`. It needs Java 21 or newer, and opens the site at http://localhost:8080. The first time,
it may also need Maven to build the site. After changing the code, run `build.bat` first.

Anywhere else, with Java and Maven installed:

    mvn package
    java -jar target/sikku.jar

**Make your own account first.** The first account becomes the keeper of the notebook, who checks what other people
write before everybody can see it.

If another program already uses port 8080, start it with `.\run.bat --server.port=8081` and open http://localhost:8081.

To open the site on phones on the same Wi-Fi, start it with `.\run.bat --server.address=0.0.0.0`, let Java through the
firewall when Windows asks, and go to `http://` followed by this computer's address and `:8080`.

## What it does

- **Draw.** Choose the dots and tap between them. Lines that crossed turn back, and lines that turned back cross. The
  board counts the lines, can turn any kolam into a single line, and says so when that can't be done without losing
  the symmetry.
- **Notebook.** Kolams with their names, where they are from, who taught them if that is known, and the order in
  which the hand drew them. Any of them can be watched being drawn, practised with a finger, or printed. If the order
  isn't known, the site works one out from the lines and says so.
- **From a photo.** Put four rings on four dots and it reads where the lines cross. It marks the places it wasn't
  sure about, for you to check.
- **Compare.** Lays one kolam on another in every way it fits and shows where they differ.
- **The rules.** What others have written about sikku kolams, with sources, kept apart from what this site works out.
- **A sheet to take along**, in Tamil and English, for asking somebody who draws.

The notebook starts with forty kolams. Twenty are taken from published sources, eight were drawn for this site, and
twelve were made at random with the button on the drawing page. Each page says which.

## The database

The site keeps its own database. There is nothing to sign up for and nothing to pay. It is one file,
`data/sikku.mv.db`, made the first time the site runs. The tables are in
[`schema.sql`](src/main/resources/schema.sql), and the queries are plain SQL next to the code that uses them.

`data/copies` has a copy for each of the last seven days the site was running. To go back to one, stop the site and
unpack it into `data`. To move the notebook to another computer, copy the `data` folder.

The footer of every page has a link that downloads the whole notebook as a table for a spreadsheet.

Nobody gets a "forgot password" email, because sending email costs money. Start the site once with
`.\run.bat --new-password="Their name"` instead. It prints a new password for them.

## Putting it online

GitHub keeps the code but can't run it. `Dockerfile` and `render.yaml` are for [Render](https://render.com), which runs
a small copy for free: sign in there with GitHub, choose New and then Blueprint, and pick this repository.

The free copy falls asleep when nobody has visited for fifteen minutes. The next visitor has to wait while it starts,
and by then it has forgotten every account and page that was made on it. So it is only for trying things out. Its pages
say so, and nobody becomes its keeper. The notebook that counts stays on the computer where `run.bat` is started.

## How a kolam is written down

As a short code, for example `3-3-3.eaf`.

`3-3-3` is the rows of dots. After the full stop there is one yes or no for every two neighbouring dots: do the lines
cross between them, or turn back? Four of those make one digit, so `eaf` is `1110 1010 1111`. Some kolams also cross
in the middle of four dots. Those come after a second full stop.

Nothing else is needed, because the lines follow from it. The whole kolam fits into a link, two pages with the same
kolam find each other, and turning or mirroring a kolam only moves the answers to other places.

## Where things are

    src/main/java/sikku/
        kolam/       the kolam itself: following lines, counting them, symmetry, making it one line, comparing
        board/       answers the questions the drawing board asks
        photo/       reads a kolam from a photograph
        notebook/    what people write, the checking, the starter pages, the daily copies
        people/      accounts and passwords
        web/         pages, error messages, and the checks every request goes through
    src/main/resources/
        schema.sql       the tables
        starters.txt     the first forty kolams and where each one came from
        pages/           the HTML
        static/          styles, scripts, fonts and pictures
    src/test/            the tests, and movements.txt with the kolams that researchers wrote down

## Tests

`build.bat`, or `mvn package`, runs 197 tests. These matter most:

- The lines of 21,000 random kolams are counted in two ways that have nothing in common: by following each line until it
  is back at its start, and by a theorem about knots that only looks at a matrix of zeros and ones. They have to agree
  every time.
- Researchers wrote sixteen kolams down as lists of hand movements. The site follows the lines of the same kolams and
  has to find the same movements.
- What the first forty pages of the notebook say about their kolams has to be true.

## What it can't do

- Petals that all meet in one point, sharp corners, a loop round two dots at once, lines that go round some dots twice,
  rows that aren't centred, and flowers or lamps drawn between the lines. The article by Tran and others, its data and
  their sample drawings have 26 kolams written as lists of hand movements. The site can hold 16 of them.
- Reading a photo by itself. It needs a person to put four rings on dots and to look at the places it marks. It was
  tried on made-up photos and on one real one.
- Saying how the kolams of one district differ from another's. That needs many more pages from many more people.
- Deciding what is right. If somebody who draws kolams says otherwise, believe them.

## Where things come from

The research behind the rules is listed on the Rules page. The main ones:

- V. Gopalan, *Symmetry classification and enumeration of square-tile sikku kolams*, 2024. [arXiv:2304.14134](https://arxiv.org/abs/2304.14134)
- V. Gopalan and B. K. VanLeeuwen, *A topological approach to creating any pulli kolam, an artform from South India*, Forma 30, 2015. [doi:10.5047/forma.2015.005](https://doi.org/10.5047/forma.2015.005).
  Brahma's knot in the notebook is from Figure 1.
- S. Nagata, *How many loops kolam loop pattern consists of*, Forma 30, 2015. [doi:10.5047/forma.2015.003](https://doi.org/10.5047/forma.2015.003).
  Two starter pages are from Figure 2.
- D. S. Silver and S. G. Williams, *On the component number of links from plane graphs*, 2015. [arXiv:1408.6815](https://arxiv.org/abs/1408.6815)
- L. Hiremath, H. Patel, I. Jem and I. Kumar, *Single-loop kolams as spanning trees*, 2026. [doi:10.22214/ijraset.2026.86363](https://doi.org/10.22214/ijraset.2026.86363).
  They prove for straight rows what the board works out for each set of dots: how few changes make one line, and which
  symmetries rule it out.
- N.-H. Tran, T. Waring, S. Atmaca and B. A. Beheim, *Entropy trade-offs in artistic design: A case study of Tamil kolam*, 2021. [doi:10.1017/ehs.2021.14](https://doi.org/10.1017/ehs.2021.14).
  Two starter pages are from Figure 1 (CC BY-NC-SA 4.0) and one is from the [data](https://github.com/nhtran93/kolam_signaling) (CC BY 4.0).
- N.-H. Tran, B. A. Beheim and T. Waring, *Creating, analyzing and visualizing kolams*, 2020, a [package for R](https://github.com/nhtran93/kolam) (GNU AGPL 3.0).
  Thirteen starter pages were made from its sample drawings. None of its code is used here.

The photograph of the kolam on a stone floor is by Arivumathi, from
[Wikimedia Commons](https://commons.wikimedia.org/wiki/File:%22kolam.jpg), under
[CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). It was made smaller.

The typefaces are Anek by Ek Type and Kavivanar by Tharique Azeez, both under the SIL Open Font License. The licences
are next to them in `static/fonts`.
